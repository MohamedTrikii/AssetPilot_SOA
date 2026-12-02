#!/usr/bin/env node
// AssetPilot — outil de gestion du Product Backlog (Node 18+, aucune dépendance).
//
//   node scripts/backlog/backlog.mjs validate                 Vérifie docs/backlog/backlog.json
//   node scripts/backlog/backlog.mjs render                   Régénère docs/backlog/PRODUCT_BACKLOG.md
//   node scripts/backlog/backlog.mjs add [options]            Ajoute un élément (ID auto)
//   node scripts/backlog/backlog.mjs set US-031 [--status done --commit sha ...]   Modifie un élément
//   node scripts/backlog/backlog.mjs add-member [options]     Ajoute un collaborateur
//   node scripts/backlog/backlog.mjs sync [--dry-run] [--repo owner/name] [--project N --owner LOGIN]
//                                                             Crée / met à jour labels, milestones et Issues GitHub,
//                                                             sous-issues (épic) et dépendances ; avec --project,
//                                                             remplit aussi les champs du tableau GitHub Projects
//
// Voir docs/backlog/README.md pour le détail.

import { readFileSync, writeFileSync, mkdtempSync, mkdirSync, rmSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { tmpdir } from 'node:os';
import { join, dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..');
const BACKLOG = join(ROOT, 'docs', 'backlog', 'backlog.json');
const MARKDOWN = join(ROOT, 'docs', 'backlog', 'PRODUCT_BACKLOG.md');
const SPRINTS_DIR = join(ROOT, 'docs', 'backlog', 'sprints');
const TEAM_SUMMARY = join(ROOT, 'docs', 'backlog', 'sprint2', 'BILAN_EQUIPE.md');
const CONTRIBUTIONS = join(ROOT, 'docs', 'backlog', 'sprint2', 'CONTRIBUTIONS.md');
const MARKER = 'backlog-id';
const MANAGED_PREFIXES = ['type:', 'priority:', 'component:', 'status:', 'epic:', 'grading:'];

// ---------------------------------------------------------------- utilitaires

function parseArgs(argv) {
  const args = { _: [] };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (!a.startsWith('--')) { args._.push(a); continue; }
    const key = a.slice(2);
    const next = argv[i + 1];
    if (next === undefined || next.startsWith('--')) args[key] = true;
    else { args[key] = args[key] === undefined ? next : [].concat(args[key], next); i++; }
  }
  return args;
}
const list = (v) => (v === undefined || v === true ? [] : [].concat(v).flatMap((s) => String(s).split(',')).map((s) => s.trim()).filter(Boolean));

const load = () => JSON.parse(readFileSync(BACKLOG, 'utf8'));
const save = (data) => writeFileSync(BACKLOG, JSON.stringify(data, null, 2) + '\n', 'utf8');
const die = (msg) => { console.error(`✖ ${msg}`); process.exit(1); };

// ---------------------------------------------------------------- validation

function validate(data) {
  const errors = [];
  const { enums } = data;
  const members = new Set(data.members.map((m) => m.id));
  const sprints = new Set(data.sprints.map((s) => s.id));
  const epics = new Set(data.epics.map((e) => e.id));
  const grading = new Set((data.grading || []).map((g) => g.id));
  const ids = new Set();

  const check = (cond, msg) => { if (!cond) errors.push(msg); };
  for (const m of data.members) {
    check(/^[a-z0-9-]+$/.test(m.id), `membre "${m.id}" : id invalide (minuscules, chiffres, tirets)`);
  }
  for (const e of data.epics) {
    check(/^EP-\d{2,}$/.test(e.id), `épic "${e.id}" : format attendu EP-01`);
    check(!ids.has(e.id), `id dupliqué : ${e.id}`); ids.add(e.id);
    check(enums.component[e.component], `${e.id} : component inconnu "${e.component}"`);
    check(enums.priority[e.priority], `${e.id} : priority inconnue "${e.priority}"`);
  }
  for (const it of data.items) {
    const p = it.id || '(sans id)';
    check(/^[A-Z]+-\d{3,}$/.test(it.id), `${p} : format attendu US-001`);
    check(!ids.has(it.id), `id dupliqué : ${it.id}`); ids.add(it.id);
    check(it.title, `${p} : title obligatoire`);
    check(epics.has(it.epic), `${p} : épic inconnu "${it.epic}"`);
    check(enums.type[it.type] && it.type !== 'epic', `${p} : type inconnu "${it.type}"`);
    check(enums.priority[it.priority], `${p} : priority inconnue "${it.priority}"`);
    check(enums.status[it.status], `${p} : status inconnu "${it.status}"`);
    check(enums.component[it.component], `${p} : component inconnu "${it.component}"`);
    check(sprints.has(it.sprint) || it.sprint === null || it.sprint === undefined, `${p} : sprint inconnu "${it.sprint}"`);
    check(it.points === undefined || it.points === null || Number.isInteger(it.points), `${p} : points doit être un entier`);
    for (const a of it.assignees || []) check(members.has(a), `${p} : membre inconnu "${a}"`);
    for (const g of it.grading || []) check(grading.has(g), `${p} : critère de grille inconnu "${g}"`);
    for (const n of it.prs || []) check(Number.isInteger(n) && n > 0, `${p} : numéro de Pull Request invalide "${n}"`);
    check(it.status === 'backlog' || (it.assignees || []).length > 0, `${p} : un élément planifié doit avoir au moins un responsable`);
  }
  for (const it of data.items) for (const d of it.depends_on || []) check(ids.has(d), `${it.id} : dépendance inconnue "${d}"`);
  return errors;
}

function validateOrDie(data) {
  const errors = validate(data);
  if (errors.length) die(`backlog.json invalide :\n  - ${errors.join('\n  - ')}`);
}

// ---------------------------------------------------------------- rendu Markdown

const memberName = (data, id) => data.members.find((m) => m.id === id)?.name ?? id;
const owners = (data, it) => ((it.assignees || []).length ? it.assignees.map((a) => memberName(data, a)).join(', ') : '—');
const STATUS_ICON = { backlog: '⚪', todo: '🔵', 'in-progress': '🟡', 'in-review': '🟣', blocked: '🔴', done: '🟢' };

function render(data) {
  const { enums } = data;
  const L = [];
  const items = data.items;
  const sum = (arr) => arr.reduce((s, i) => s + (i.points || 0), 0);

  L.push(`# Product Backlog — ${data.project.name}`, '');
  L.push(`> Fichier **généré** depuis [backlog.json](backlog.json) par \`node scripts/backlog/backlog.mjs render\` — ne pas modifier à la main.`);
  L.push(`> Comment ajouter un élément ou un membre : [README.md](README.md).`, '');

  const done = items.filter((i) => i.status === 'done');
  L.push('## Vue d’ensemble', '');
  L.push(`- **${items.length}** éléments, **${sum(items)}** points — **${done.length}** terminés (${sum(done)} pts, ${Math.round((100 * sum(done)) / Math.max(1, sum(items)))} %)`);
  L.push(`- Statuts : ${Object.keys(enums.status).map((s) => `${STATUS_ICON[s] ?? ''} ${enums.status[s]} (${items.filter((i) => i.status === s).length})`).join(' · ')}`, '');

  L.push('## Équipe et charge', '');
  L.push('| Membre | GitHub | Rôle | Éléments | Points | Terminés | Fait (part) | Reste à faire (part) | Total (part) |', '|---|---|---|---:|---:|---:|---:|---:|---:|');
  // Part réelle : une tâche partagée est divisée entre ses membres
  const share = (arr) => arr.reduce((s, i) => s + (i.points || 0) / i.assignees.length, 0);
  const fmt = (n) => n.toFixed(1).replace('.', ',');
  for (const m of data.members) {
    const mine = items.filter((i) => (i.assignees || []).includes(m.id));
    const done = mine.filter((i) => i.status === 'done');
    L.push(`| ${m.name} | ${m.github ? `@${m.github}` : '—'} | ${m.role ?? ''} | ${mine.length} | ${sum(mine)} | ${done.length} | ${fmt(share(done))} | ${fmt(share(mine.filter((i) => i.status !== 'done')))} | **${fmt(share(mine))}** |`);
  }
  L.push('', '_Un élément affecté à plusieurs membres est une tâche collective ; le premier nommé est le responsable principal._  ');
  L.push('_Éléments et Points comptent chaque tâche partagée en entier. « Fait » et « Reste à faire » donnent la part réelle de chacun (tâche partagée divisée entre ses membres)._', '');
  if (data.project.note) L.push(`> ${data.project.note}`, '');

  L.push('## Sprints', '');
  L.push('| Sprint | Période | Objectif | Éléments | Points |', '|---|---|---|---:|---:|');
  for (const s of data.sprints) {
    const its = items.filter((i) => i.sprint === s.id);
    L.push(`| **${s.title}** | ${s.start} → ${s.end} | ${s.goal} | ${its.length} | ${sum(its)} |`);
  }
  L.push('');

  if ((data.grading || []).length) {
    L.push('## Couverture de la grille d’évaluation', '');
    L.push('| Critère | Barème | Éléments | Terminés | Restants |', '|---|---:|---|---:|---|');
    for (const g of data.grading) {
      const its = items.filter((i) => (i.grading || []).includes(g.id));
      const left = its.filter((i) => i.status !== 'done');
      L.push(`| ${g.id} — ${g.title} | ${g.points} | ${its.map((i) => i.id).join(', ') || '⚠️ aucun'} | ${its.length - left.length}/${its.length} | ${left.map((i) => i.id).join(', ') || '✅'} |`);
    }
    L.push('');
  }

  L.push('## Backlog complet par partie', '', '_Chaque partie du projet (épic) avec ses tâches et leur(s) responsable(s)._', '');
  for (const e of data.epics) {
    const its = items.filter((i) => i.epic === e.id);
    L.push(`### ${e.id} — ${e.title}`, '', `${e.description}  `, `Composant : ${enums.component[e.component].label} · ${its.length} éléments · ${sum(its)} pts`, '');
    if (!its.length) { L.push('_Aucun élément._', ''); continue; }
    L.push('| ID | Élément | Type | Priorité | Pts | Sprint | Responsable(s) | Statut | Réf. |', '|---|---|---|---|---:|---|---|---|---|');
    for (const i of its) {
      L.push(`| ${i.id} | ${i.title} | ${enums.type[i.type]} | ${enums.priority[i.priority]} | ${i.points ?? '—'} | ${i.sprint ?? '—'} | ${owners(data, i)} | ${STATUS_ICON[i.status] ?? ''} ${enums.status[i.status]} | ${(i.refs || []).join(', ')} |`);
    }
    L.push('');
  }

  L.push('## Tâches de chaque membre', '');
  const epicTitle = (id) => (data.epics.find((e) => e.id === id) || {}).title || id;
  for (const m of data.members) {
    const mine = items.filter((i) => (i.assignees || []).includes(m.id));
    const solo = mine.filter((i) => i.assignees.length === 1);
    L.push(`### ${m.name} — ${m.role ?? ''}`, '');
    L.push(`${mine.length} éléments (${solo.length} individuels, ${mine.length - solo.length} partagés) · ${sum(mine)} pts · ${mine.filter((i) => i.status === 'done').length} terminés`, '');
    L.push('| ID | Tâche | Partie | Sprint | Pts | Avec | Statut |', '|---|---|---|---|---:|---|---|');
    const order = (i) => (i.sprint ?? 'S9') + (i.assignees.length > 1 ? '1' : '0') + i.id;
    for (const i of [...mine].sort((a, b) => order(a).localeCompare(order(b)))) {
      const others = i.assignees.filter((a) => a !== m.id);
      const avec = !others.length ? '—' : others.length === data.members.length - 1 ? 'toute l’équipe' : others.map((a) => memberName(data, a)).join(', ');
      L.push(`| ${i.id} | ${i.title} | ${epicTitle(i.epic)} | ${i.sprint ?? '—'} | ${i.points ?? '—'} | ${avec} | ${STATUS_ICON[i.status] ?? ''} ${enums.status[i.status]} |`);
    }
    L.push('');
  }
  const free = items.filter((i) => !(i.assignees || []).length);
  if (free.length) {
    L.push('### Innovation et créativité — à prendre librement', '');
    L.push('| ID | Tâche | Sprint | Pts |', '|---|---|---|---:|');
    for (const i of free) L.push(`| ${i.id} | ${i.title} | ${i.sprint ?? '—'} | ${i.points ?? '—'} |`);
    L.push('');
  }

  L.push('## Détail des éléments', '');
  for (const i of items) {
    L.push(`<details><summary><b>${i.id}</b> — ${i.title}</summary>`, '');
    if (i.story) L.push(`_${i.story}_`, '');
    L.push(`**Épic :** ${i.epic} · **Sprint :** ${i.sprint ?? '—'} · **Points :** ${i.points ?? '—'} · **Responsable(s) :** ${owners(data, i)}${(i.grading || []).length ? ` · **Grille :** ${i.grading.join(', ')}` : ''}`, '');
    if ((i.acceptance || []).length) {
      L.push('**Critères d’acceptation**', '');
      for (const c of i.acceptance) L.push(`- [${i.status === 'done' ? 'x' : ' '}] ${c}`);
      L.push('');
    }
    if ((i.depends_on || []).length) L.push(`**Dépend de :** ${i.depends_on.join(', ')}`, '');
    if (i.branch || (i.commits || []).length || (i.prs || []).length) {
      const parts = [
        ...(i.branch ? [`branche \`${i.branch}\``] : []),
        ...((i.prs || []).length ? [`PR ${i.prs.map((n) => (data.project.repo ? `[#${n}](https://github.com/${data.project.repo}/pull/${n})` : `#${n}`)).join(', ')}`] : []),
        ...((i.commits || []).length ? [(i.commits || []).map((c) => (data.project.repo ? `[\`${c}\`](https://github.com/${data.project.repo}/commit/${c})` : `\`${c}\``)).join(', ')] : []),
      ];
      L.push(`**Réalisation :** ${parts.join(' · ')}`, '');
    }
    L.push('</details>', '');
  }

  L.push('## Définition de « Terminé » (DoD)', '');
  L.push('- Code relu et intégré dans `develop` via Pull Request approuvée par au moins un autre membre.');
  L.push('- Tests du composant passants (`mvn test`) et critères d’acceptation satisfaits.');
  L.push('- Contrats (OpenAPI, .proto, XSD/WSDL) et documentation à jour.', '');
  return L.join('\n');
}

// ---------------------------------------------------------------- Sprint Backlog

function renderSprint(data, s) {
  const { enums } = data;
  const its = data.items.filter((i) => i.sprint === s.id);
  const sum = (arr) => arr.reduce((t, i) => t + (i.points || 0), 0);
  const done = its.filter((i) => i.status === 'done');
  const L = [];
  L.push(`# Sprint Backlog — ${s.title}`, '');
  L.push(`> Fichier **généré** depuis [../backlog.json](../backlog.json) par \`node scripts/backlog/backlog.mjs render\`.`);
  L.push(`> Milestone GitHub : « ${s.title} ».`, '');
  L.push(`**Période :** ${s.start} → ${s.end}  `, `**Objectif du sprint :** ${s.goal}`, '');
  L.push(`**Avancement :** ${done.length}/${its.length} éléments · ${sum(done)}/${sum(its)} points (${Math.round((100 * sum(done)) / Math.max(1, sum(its)))} %)`, '');

  L.push('## Éléments engagés', '');
  if (!its.length) L.push('_Aucun élément planifié pour ce sprint._', '');
  else {
    L.push('| ID | Élément | Épic | Priorité | Pts | Responsable(s) | Statut |', '|---|---|---|---|---:|---|---|');
    for (const i of its) L.push(`| ${i.id} | ${i.title} | ${i.epic} | ${enums.priority[i.priority]} | ${i.points ?? '—'} | ${owners(data, i)} | ${STATUS_ICON[i.status] ?? ''} ${enums.status[i.status]} |`);
    L.push('');
  }

  L.push('## Répartition par membre', '');
  L.push('| Membre | Éléments | Points | Terminés |', '|---|---|---:|---:|');
  for (const m of data.members) {
    const mine = its.filter((i) => (i.assignees || []).includes(m.id));
    L.push(`| ${m.name} | ${mine.map((i) => i.id).join(', ') || '—'} | ${sum(mine)} | ${mine.filter((i) => i.status === 'done').length}/${mine.length} |`);
  }
  L.push('');

  L.push('## Tableau', '');
  for (const st of Object.keys(enums.status)) {
    const col = its.filter((i) => i.status === st);
    if (col.length) L.push(`- **${STATUS_ICON[st] ?? ''} ${enums.status[st]}** : ${col.map((i) => `${i.id} ${i.title}`).join(' · ')}`);
  }
  L.push('');

  L.push('## Revue et rétrospective', '');
  L.push(s.review ? s.review : '_À compléter en fin de sprint dans le champ `review` du sprint (backlog.json)._', '');
  return L.join('\n');
}

// ---------------------------------------------------------------- ajout

function nextId(data, prefix) {
  const nums = data.items.filter((i) => i.id.startsWith(prefix + '-')).map((i) => parseInt(i.id.split('-')[1], 10));
  return `${prefix}-${String((nums.length ? Math.max(...nums) : 0) + 1).padStart(3, '0')}`;
}

function cmdAdd(args) {
  const data = load();
  if (!args.title || !args.epic) die('usage : add --title "..." --epic EP-03 [--type story|task|bug|spike] [--priority must|should|could|wont] [--points 3] [--sprint S3] [--component asset] [--assignee yessine,omar] [--status todo] [--story "En tant que ..."] [--ac "critère 1" --ac "critère 2"] [--depends US-008] [--ref B04] [--grading C2,C7]');
  const epic = data.epics.find((e) => e.id === args.epic);
  const type = args.type || 'story';
  const item = {
    id: args.id || nextId(data, type === 'bug' ? 'BUG' : 'US'),
    epic: args.epic,
    type,
    priority: args.priority || 'should',
    points: args.points !== undefined ? parseInt(args.points, 10) : null,
    sprint: args.sprint || null,
    component: args.component || epic?.component,
    assignees: list(args.assignee),
    status: args.status || (list(args.assignee).length ? 'todo' : 'backlog'),
    refs: list(args.ref ?? args.refs),
    depends_on: list(args.depends),
    grading: list(args.grading),
    title: args.title,
    story: args.story || '',
    acceptance: [].concat(args.ac || []),
  };
  data.items.push(item);
  validateOrDie(data);
  save(data);
  console.log(`✔ ${item.id} ajouté : ${item.title}`);
  console.log('  Étapes suivantes : node scripts/backlog/backlog.mjs render && node scripts/backlog/backlog.mjs sync');
}

// Modifie un ou plusieurs éléments existants sans ouvrir le JSON.
function cmdSet(args) {
  const data = load();
  const ids = args._.slice(1);
  if (!ids.length) die('usage : set US-031 [US-032 ...] [--status done] [--assignee a,b | --add-assignee a] [--sprint S4] [--priority must] [--points 5] [--title "..."] [--story "..."] [--ac "critère ajouté"] [--branch feature/x] [--commit sha] [--pr 42] [--grading C6] [--depends US-008]');
  const scalar = { status: 'status', sprint: 'sprint', priority: 'priority', title: 'title', story: 'story', component: 'component', epic: 'epic', type: 'type', branch: 'branch' };
  for (const id of ids) {
    const it = data.items.find((i) => i.id === id);
    if (!it) die(`élément inconnu : ${id}`);
    for (const [opt, key] of Object.entries(scalar)) if (typeof args[opt] === 'string') it[key] = args[opt];
    if (args.points !== undefined) it.points = parseInt(args.points, 10);
    if (args.assignee !== undefined) it.assignees = list(args.assignee);
    for (const a of list(args['add-assignee'])) if (!(it.assignees ||= []).includes(a)) it.assignees.push(a);
    if (args.ac !== undefined) it.acceptance = [...(it.acceptance || []), ...[].concat(args.ac)];
    if (args.grading !== undefined) it.grading = list(args.grading);
    if (args.depends !== undefined) it.depends_on = list(args.depends);
    for (const c of list(args.commit)) if (!(it.commits ||= []).includes(c)) it.commits.push(c);
    for (const n of list(args.pr).map(Number)) if (!(it.prs ||= []).includes(n)) it.prs.push(n);
    console.log(`✔ ${id} mis à jour (${E(data, it)})`);
  }
  validateOrDie(data);
  save(data);
  renderAll(data);
}
const E = (data, it) => `${data.enums.status[it.status]}, sprint ${it.sprint ?? '—'}, ${(it.assignees || []).join(', ') || 'non affecté'}`;

// ---------------------------------------------------------------- bilan de l'équipe

const pts = (arr) => arr.reduce((t, i) => t + (i.points || 0), 0);
const part = (arr) => arr.reduce((t, i) => t + (i.points || 0) / Math.max(1, i.assignees.length), 0);
const num = (n) => (Number.isInteger(n) ? String(n) : n.toFixed(1).replace('.', ','));
const pct = (a, b) => `${Math.round((100 * a) / Math.max(1, b))} %`;
const INNOVATION_EPIC = 'EP-11';

/** Tableau résumé : avancement de l'équipe et de chaque membre */
function renderTeamSummary(data) {
  const { enums } = data;
  const items = data.items;
  const done = items.filter((i) => i.status === 'done');
  const L = [];
  L.push(`# Bilan de l'équipe — ${data.project.name}`, '');
  L.push(`> Fichier **généré** depuis [../backlog.json](../backlog.json) par \`node scripts/backlog/backlog.mjs render\` — ne pas modifier à la main.`);
  L.push(`> Détail de chaque membre : [CONTRIBUTIONS.md](CONTRIBUTIONS.md).`, '');

  L.push('## Avancement global', '');
  L.push('| Indicateur | Valeur |', '|---|---:|');
  L.push(`| Tâches terminées | ${done.length} / ${items.length} (${pct(done.length, items.length)}) |`);
  L.push(`| Points terminés | ${pts(done)} / ${pts(items)} (${pct(pts(done), pts(items))}) |`);
  for (const st of Object.keys(enums.status)) {
    const n = items.filter((i) => i.status === st).length;
    if (n) L.push(`| ${STATUS_ICON[st] ?? ''} ${enums.status[st]} | ${n} |`);
  }
  L.push('');

  // Travail minimum (épics du sujet) et innovation (bonus) sont comptés à part ; une tâche partagée
  // est divisée entre ses membres : la somme des parts égale le total de l'équipe.
  const isInnovation = (i) => i.epic === INNOVATION_EPIC;
  const core = items.filter((i) => !isInnovation(i));
  const ofMember = (arr, m) => arr.filter((i) => i.assignees.includes(m.id));

  L.push('## Ce que chacun a fait', '');
  L.push('| Membre | Rôle | Résumé (mots-clés) |', '|---|---|---|');
  for (const m of data.members) L.push(`| **${m.name}** | ${m.role ?? ''} | ${m.keywords ?? '—'} |`);
  L.push('', `_Mots-clés : champ keywords de chaque membre dans backlog.json. Détail tâche par tâche : [CONTRIBUTIONS.md](CONTRIBUTIONS.md)._`, '');

  L.push('## Travail minimum par membre', '');
  L.push('Le travail exigé par le sujet : son service, la Gateway, les tests, Docker, la documentation. Une tâche partagée est divisée entre ses membres.', '');
  L.push('| Membre | Rôle | Tâches terminées | Points faits | Points attribués | Avancement | Part de l\'équipe | Reste à faire |',
    '|---|---|---:|---:|---:|---:|---:|---|');
  // Total de l'équipe : une tâche partagée compte en entier (la somme des parts de ses membres)
  const coreDoneTotal = pts(core.filter((i) => i.status === 'done'));
  for (const m of data.members) {
    const mine = ofMember(core, m);
    const ok = mine.filter((i) => i.status === 'done');
    const left = mine.filter((i) => i.status !== 'done');
    L.push(`| **${m.name}** | ${m.role ?? ''} | ${ok.length} / ${mine.length} | ${num(Math.round(part(ok) * 10) / 10)} | ${num(Math.round(part(mine) * 10) / 10)} | ${pct(part(ok), part(mine))} | ${pct(part(ok), coreDoneTotal)} | ${left.map((i) => i.id).join(', ') || '—'} |`);
  }
  L.push(`| **Équipe** | | ${core.filter((i) => i.status === 'done').length} / ${core.length} | ${coreDoneTotal} | ${pts(core)} | ${pct(coreDoneTotal, pts(core))} | 100 % | |`, '');

  const innovation = items.filter(isInnovation);
  L.push('## Innovation par membre (en plus du travail minimum)', '');
  L.push(`Tâches libres de l'épic ${INNOVATION_EPIC} : chacun choisit de les prendre, elles s'ajoutent à sa contribution sans entrer dans la comparaison ci-dessus.`, '');
  L.push('| Membre | Tâches terminées | Points faits | Tâches |', '|---|---:|---:|---|');
  for (const m of data.members) {
    const mine = ofMember(innovation, m);
    const ok = mine.filter((i) => i.status === 'done');
    L.push(`| **${m.name}** | ${ok.length} / ${mine.length} | ${num(Math.round(part(ok) * 10) / 10)} | ${ok.map((i) => i.id).join(', ') || '—'} |`);
  }
  L.push('');
  L.push('_Les points sont l\'estimation de l\'effort de chaque tâche (backlog.json), pas un temps passé ni une note._', '');

  L.push('## Par sprint', '');
  L.push('| Sprint | Période | Tâches terminées | Points terminés |', '|---|---|---:|---:|');
  for (const sp of data.sprints) {
    const its = items.filter((i) => i.sprint === sp.id);
    const ok = its.filter((i) => i.status === 'done');
    L.push(`| ${sp.title} | ${sp.start} → ${sp.end} | ${ok.length} / ${its.length} | ${pts(ok)} / ${pts(its)} (${pct(pts(ok), pts(its))}) |`);
  }
  L.push('');

  const mustLeft = items.filter((i) => i.status !== 'done' && i.priority === 'must');
  L.push('## Obligatoire restant (Must have)', '');
  if (!mustLeft.length) L.push('_Tout le travail obligatoire est terminé._', '');
  else {
    L.push('| ID | Tâche | Responsable(s) | Statut |', '|---|---|---|---|');
    for (const i of mustLeft) L.push(`| ${i.id} | ${i.title} | ${owners(data, i)} | ${STATUS_ICON[i.status] ?? ''} ${enums.status[i.status]} |`);
    L.push('');
  }
  return L.join('\n');
}

/** Travail de chaque membre : ce qu'il a terminé et ce qu'il lui reste */
function renderContributions(data) {
  const { enums } = data;
  const L = [];
  L.push(`# Contributions de chaque membre — ${data.project.name}`, '');
  L.push(`> Fichier **généré** depuis [../backlog.json](../backlog.json) par \`node scripts/backlog/backlog.mjs render\` — ne pas modifier à la main.`);
  L.push(`> Tableau résumé : [BILAN_EQUIPE.md](BILAN_EQUIPE.md). Une tâche partagée apparaît chez chacun de ses membres (« avec … »).`, '');
  L.push('## Sommaire', '');
  for (const m of data.members) L.push(`- [${m.name}](#${m.id}) — ${m.role ?? ''}`);
  L.push('');

  const row = (m, i) => {
    const others = i.assignees.filter((a) => a !== m.id).map((a) => memberName(data, a).split(' ')[0]);
    return `| ${i.id} | ${i.title} | ${i.points ?? '—'} | ${others.length ? `avec ${others.join(', ')}` : 'seul'} | ${i.branch ?? '—'} |`;
  };
  for (const m of data.members) {
    const mine = data.items.filter((i) => i.assignees.includes(m.id));
    const ok = mine.filter((i) => i.status === 'done');
    const left = mine.filter((i) => i.status !== 'done');
    L.push(`<a id="${m.id}"></a>`, '', `## ${m.name}`, '');
    L.push(`**Rôle :** ${m.role ?? '—'}${m.github ? ` · GitHub @${m.github}` : ''}  `);
    if (m.keywords) L.push(`**En bref :** ${m.keywords}  `);
    const coreMine = mine.filter((i) => i.epic !== INNOVATION_EPIC);
    const coreOk = coreMine.filter((i) => i.status === 'done');
    const innovOk = ok.filter((i) => i.epic === INNOVATION_EPIC);
    const r = (n) => num(Math.round(n * 10) / 10);
    L.push(`**Travail minimum :** ${coreOk.length} / ${coreMine.length} tâches terminées · ${r(part(coreOk))} / ${r(part(coreMine))} points (part réelle, tâches partagées divisées)  `);
    L.push(`**Innovation :** ${innovOk.length} tâche(s) terminée(s) · ${r(part(innovOk))} points, en plus du travail minimum`, '');
    for (const [label, filter] of [
      ['Terminé — son service et le travail obligatoire', (i) => i.epic !== INNOVATION_EPIC],
      ['Terminé — innovation (en plus du travail minimum)', (i) => i.epic === INNOVATION_EPIC],
    ]) {
      const list = ok.filter(filter);
      if (!list.length) continue;
      L.push(`### ${label}`, '', '| ID | Tâche | Pts | Réalisée | Branche |', '|---|---|---:|---|---|');
      for (const i of list) L.push(row(m, i));
      L.push('');
    }
    L.push('### Reste à faire', '');
    if (!left.length) L.push('_Rien : toutes ses tâches sont terminées._', '');
    else {
      L.push('| ID | Tâche | Priorité | Statut | Avec |', '|---|---|---|---|---|');
      for (const i of left) {
        const others = i.assignees.filter((a) => a !== m.id).map((a) => memberName(data, a).split(' ')[0]);
        L.push(`| ${i.id} | ${i.title} | ${enums.priority[i.priority]} | ${STATUS_ICON[i.status] ?? ''} ${enums.status[i.status]} | ${others.join(', ') || '—'} |`);
      }
      L.push('');
    }
  }
  const free = data.items.filter((i) => !i.assignees.length && i.status !== 'done');
  if (free.length) {
    L.push('## Tâches sans responsable', '', '| ID | Tâche | Priorité | Pts |', '|---|---|---|---:|');
    for (const i of free) L.push(`| ${i.id} | ${i.title} | ${enums.priority[i.priority]} | ${i.points ?? '—'} |`);
    L.push('');
  }
  return L.join('\n');
}

function renderAll(d) {
  writeFileSync(MARKDOWN, render(d), 'utf8');
  mkdirSync(dirname(TEAM_SUMMARY), { recursive: true });
  writeFileSync(TEAM_SUMMARY, renderTeamSummary(d), 'utf8');
  writeFileSync(CONTRIBUTIONS, renderContributions(d), 'utf8');
  mkdirSync(SPRINTS_DIR, { recursive: true });
  for (const s of d.sprints) writeFileSync(join(SPRINTS_DIR, `${s.id}.md`), renderSprint(d, s), 'utf8');
  console.log('✔ PRODUCT_BACKLOG.md, sprint2/BILAN_EQUIPE.md, sprint2/CONTRIBUTIONS.md et sprints/*.md régénérés');
}

function cmdAddMember(args) {
  const data = load();
  if (!args.id || !args.name) die('usage : add-member --id prenom --name "Prénom Nom" [--github login] [--role "..."]');
  if (data.members.some((m) => m.id === args.id)) die(`le membre "${args.id}" existe déjà`);
  data.members.push({ id: args.id, name: args.name, github: args.github || '', role: args.role || '' });
  validateOrDie(data);
  save(data);
  console.log(`✔ membre ${args.id} ajouté. Pensez à l'inviter comme collaborateur du dépôt pour pouvoir lui assigner des Issues.`);
}

// ---------------------------------------------------------------- synchronisation GitHub

function makeGh(dryRun) {
  const run = (args, { mutate = true } = {}) => {
    if (dryRun && mutate) { console.log(`  [dry-run] gh ${args.map((a) => (/\s/.test(a) ? JSON.stringify(a) : a)).join(' ')}`); return ''; }
    return execFileSync('gh', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] }).trim();
  };
  return run;
}

function issueBody(data, it, numbers) {
  const { enums } = data;
  const ref = (id) => (numbers[id] ? `${id} (#${numbers[id]})` : id);
  const B = [];
  B.push(`**${enums.type[it.type]}** · Épic ${ref(it.epic)} · Sprint ${it.sprint ?? '—'} · ${it.points ?? '—'} pts · ${enums.priority[it.priority]}`);
  B.push(`Responsable(s) : ${owners(data, it)}${(it.refs || []).length ? ` · Réf. planification : ${it.refs.join(', ')}` : ''}`, '');
  if (it.story) B.push('### User story', '', it.story, '');
  if ((it.acceptance || []).length) {
    B.push('### Critères d’acceptation', '');
    for (const c of it.acceptance) B.push(`- [${it.status === 'done' ? 'x' : ' '}] ${c}`);
    B.push('');
  }
  if ((it.depends_on || []).length) B.push('### Dépendances', '', ...it.depends_on.map((d) => `- ${ref(d)}`), '');
  if (it.branch || (it.commits || []).length || (it.prs || []).length) B.push('### Réalisation', '', ...(it.branch ? [`- Branche : \`${it.branch}\``] : []), ...(it.prs || []).map((n) => `- Pull request #${n}`), ...(it.commits || []).map((c) => `- Commit ${c}`), '');
  B.push(`<!-- ${MARKER}: ${it.id} — généré depuis docs/backlog/backlog.json ; modifier ce fichier plutôt que l'Issue -->`);
  return B.join('\n');
}

function epicBody(data, e, numbers) {
  const children = data.items.filter((i) => i.epic === e.id);
  const B = [`**Épic** · ${data.enums.component[e.component].label} · ${data.enums.priority[e.priority]}`, '', e.description, '', '### Éléments', ''];
  for (const c of children) B.push(`- [${c.status === 'done' ? 'x' : ' '}] ${numbers[c.id] ? `#${numbers[c.id]}` : c.id} ${c.id} — ${c.title}`);
  B.push('', `<!-- ${MARKER}: ${e.id} — généré depuis docs/backlog/backlog.json -->`);
  return B.join('\n');
}

// ---------------------------------------------------------------- GitHub : relations et Projects

/** Appel GraphQL via `gh api graphql --input` (le corps passe par un fichier : pas de souci d'échappement). */
function makeGql(gh, dryRun) {
  const dir = mkdtempSync(join(tmpdir(), 'backlog-gql-'));
  let n = 0;
  return (query, variables = {}, { mutate = /^\s*mutation/.test(query) } = {}) => {
    if (dryRun && mutate) { console.log(`  [dry-run] graphql ${query.replace(/\s+/g, ' ').slice(0, 90)}…`); return null; }
    const f = join(dir, `q${n++}.json`);
    writeFileSync(f, JSON.stringify({ query, variables }), 'utf8');
    let res;
    for (let attempt = 1; ; attempt++) {
      try { res = JSON.parse(gh(['api', 'graphql', '--input', f], { mutate: false })); break; }
      catch (e) {
        // 502 / limite secondaire de GitHub : on réessaie avec un délai croissant
        if (attempt >= 4) throw e;
        console.log(`  … GitHub a répondu une erreur (${String(e.stderr || e.message).trim().split('\n')[0]}), nouvel essai ${attempt + 1}/4`);
        Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 3000 * attempt);
      }
    }
    if (res.errors) die(`GraphQL : ${JSON.stringify(res.errors)}`);
    return res.data;
  };
}

/** Index des Issues du dépôt : numéro → identifiant REST (pour sous-issues et dépendances). */
function restIds(gh, repo) {
  const out = gh(['api', '--paginate', `repos/${repo}/issues?state=all&per_page=100`, '--jq', '.[] | "\\(.number) \\(.id)"'], { mutate: false });
  return Object.fromEntries(out.split('\n').filter(Boolean).map((l) => l.split(' ').map(Number)));
}

function syncRelations(gh, data, repo, numbers, dryRun) {
  const listed = restIds(gh, repo);
  // Une Issue créée juste avant peut manquer dans la liste (délai de l'API) : on la lit alors directement
  const ids = new Proxy(listed, {
    get: (t, num) => t[num] ?? (t[num] = Number(gh(['api', `repos/${repo}/issues/${num}`, '--jq', '.id'], { mutate: false }).trim())),
  });
  const sub = (num) => JSON.parse(gh(['api', `repos/${repo}/issues/${num}/sub_issues?per_page=100`], { mutate: false }) || '[]').map((i) => i.number);

  console.log('→ Sous-issues (épic → éléments)');
  for (const e of data.epics) {
    const parent = numbers[e.id];
    if (!parent) continue;
    const have = new Set(sub(parent));
    for (const it of data.items.filter((i) => i.epic === e.id)) {
      const child = numbers[it.id];
      if (!child || have.has(child)) continue;
      gh(['api', '-X', 'POST', `repos/${repo}/issues/${parent}/sub_issues`, '-F', `sub_issue_id=${ids[child]}`, '-F', 'replace_parent=true', '--silent']);
      console.log(`  + #${child} ${it.id} sous ${e.id} (#${parent})`);
    }
  }

  console.log('→ Dépendances (bloqué par)');
  for (const it of data.items.filter((i) => (i.depends_on || []).length)) {
    const num = numbers[it.id];
    if (!num) continue;
    const have = new Set(JSON.parse(gh(['api', `repos/${repo}/issues/${num}/dependencies/blocked_by?per_page=100`], { mutate: false }) || '[]').map((i) => i.number));
    for (const d of it.depends_on) {
      const dn = numbers[d];
      if (!dn || have.has(dn)) continue;
      gh(['api', '-X', 'POST', `repos/${repo}/issues/${num}/dependencies/blocked_by`, '-F', `issue_id=${ids[dn]}`, '--silent']);
      console.log(`  + #${num} ${it.id} bloqué par #${dn} ${d}`);
    }
  }
}

const PROJECT_STATUS = {
  backlog: ['Backlog', 'GRAY', 'Pas encore planifié'],
  todo: ['Todo', 'BLUE', 'Planifié dans le sprint, pas commencé'],
  'in-progress': ['In Progress', 'YELLOW', 'En cours de réalisation'],
  'in-review': ['In Review', 'PURPLE', 'Pull Request ouverte, en relecture'],
  blocked: ['Blocked', 'RED', 'Bloqué : voir les dépendances'],
  done: ['Done', 'GREEN', 'Intégré dans develop, DoD respectée'],
};

/** Champs du tableau, dérivés de backlog.json. */
function projectFields(data) {
  const C = ['BLUE', 'GREEN', 'PURPLE', 'ORANGE', 'GRAY', 'PINK', 'RED', 'YELLOW'];
  const opts = (pairs) => pairs.map(([name, color, description], i) => ({ name, color: color || C[i % C.length], description: description || '' }));
  return [
    { name: 'Status', type: 'SINGLE_SELECT', options: opts(Object.values(PROJECT_STATUS)) },
    { name: 'Priority', type: 'SINGLE_SELECT', options: opts(Object.entries(data.enums.priority).map(([k, v]) => [v, { must: 'RED', should: 'YELLOW', could: 'GREEN', wont: 'GRAY' }[k]])) },
    { name: 'Story points', type: 'NUMBER' },
    { name: 'Sprint', type: 'ITERATION' },
    { name: 'Item type', type: 'SINGLE_SELECT', options: opts(Object.entries(data.enums.type).map(([k, v]) => [v, { epic: 'PURPLE', story: 'BLUE', task: 'GRAY', bug: 'RED', spike: 'ORANGE' }[k]])) },
    { name: 'Component', type: 'SINGLE_SELECT', options: opts(Object.values(data.enums.component).map((c) => [c.label])) },
    { name: 'Epic', type: 'SINGLE_SELECT', options: opts(data.epics.map((e) => [`${e.id} ${e.title}`.slice(0, 60)])) },
    { name: 'Branch', type: 'TEXT' },
  ];
}

const daysBetween = (a, b) => Math.round((Date.parse(b) - Date.parse(a)) / 86400000) + 1;

function syncProject(gh, data, repo, owner, number, numbers, dryRun) {
  const gql = makeGql(gh, dryRun);
  console.log(`→ GitHub Projects #${number} (${owner})`);
  const FIELDS_Q = `fields(first:50){nodes{
    ... on ProjectV2FieldCommon{id name dataType}
    ... on ProjectV2SingleSelectField{options{id name}}
    ... on ProjectV2IterationField{configuration{iterations{id title startDate duration} completedIterations{id title startDate duration}}}}}`;
  const ownerQ = (q) => `query($login:String!,$n:Int!){user(login:$login){projectV2(number:$n){id ${q}}}}`;
  const getProject = () => gql(ownerQ(FIELDS_Q), { login: owner, n: number }).user.projectV2;
  let project = getProject();
  const pid = project.id;

  // 4a. Champs : création ou mise à jour des options
  for (const f of projectFields(data)) {
    const cur = project.fields.nodes.find((x) => x.name === f.name);
    if (f.type === 'ITERATION') {
      const iterations = data.sprints.map((s) => ({ title: s.title, startDate: s.start, duration: daysBetween(s.start, s.end) }));
      const config = { startDate: data.sprints[0].start, duration: 7, iterations };
      const have = cur ? [...cur.configuration.iterations, ...cur.configuration.completedIterations].map((i) => `${i.title}|${i.startDate}|${i.duration}`).sort().join() : null;
      if (!cur) { gql('mutation($i:CreateProjectV2FieldInput!){createProjectV2Field(input:$i){clientMutationId}}', { i: { projectId: pid, dataType: 'ITERATION', name: f.name, iterationConfiguration: config } }); console.log(`  + champ ${f.name}`); }
      else if (have !== iterations.map((i) => `${i.title}|${i.startDate}|${i.duration}`).sort().join()) { gql('mutation($i:UpdateProjectV2FieldInput!){updateProjectV2Field(input:$i){clientMutationId}}', { i: { fieldId: cur.id, iterationConfiguration: config } }); console.log(`  ~ champ ${f.name}`); }
      continue;
    }
    if (!cur) {
      gql('mutation($i:CreateProjectV2FieldInput!){createProjectV2Field(input:$i){clientMutationId}}', { i: { projectId: pid, dataType: f.type, name: f.name, ...(f.options ? { singleSelectOptions: f.options } : {}) } });
      console.log(`  + champ ${f.name}`);
    } else if (f.options && cur.options.map((o) => o.name).join('|') !== f.options.map((o) => o.name).join('|')) {
      gql('mutation($i:UpdateProjectV2FieldInput!){updateProjectV2Field(input:$i){clientMutationId}}', { i: { fieldId: cur.id, singleSelectOptions: f.options } });
      console.log(`  ~ champ ${f.name} (options)`);
    }
  }
  if (dryRun) return;
  project = getProject();
  const field = Object.fromEntries(project.fields.nodes.filter((x) => x.name).map((x) => [x.name, x]));
  const opt = (fname, oname) => field[fname].options.find((o) => o.name === oname)?.id;
  const iterId = (title) => [...field.Sprint.configuration.iterations, ...field.Sprint.configuration.completedIterations].find((i) => i.title === title)?.id;

  // 4b. Vues (créées si absentes ; le regroupement et le tri se règlent dans l'interface)
  const VIEWS = [
    { name: 'Kanban', layout: 'BOARD_LAYOUT', filter: '-label:"type:epic"', fields: ['Title', 'Assignees', 'Priority', 'Story points', 'Sprint', 'Component', 'Linked pull requests'] },
    { name: 'Sprint courant', layout: 'BOARD_LAYOUT', filter: 'sprint:@current -label:"type:epic"', fields: ['Title', 'Assignees', 'Priority', 'Story points', 'Component', 'Linked pull requests'] },
    { name: 'Product Backlog', layout: 'TABLE_LAYOUT', filter: '-label:"type:epic"', fields: ['Title', 'Status', 'Priority', 'Story points', 'Sprint', 'Epic', 'Component', 'Assignees', 'Branch', 'Linked pull requests'] },
    { name: 'Roadmap', layout: 'ROADMAP_LAYOUT', filter: '-label:"type:epic"', fields: [] },
    { name: 'Épics', layout: 'TABLE_LAYOUT', filter: 'label:"type:epic"', fields: ['Title', 'Status', 'Sub-issues progress', 'Priority', 'Component'] },
    { name: 'Mes tâches', layout: 'TABLE_LAYOUT', filter: 'assignee:@me -is:closed', fields: ['Title', 'Status', 'Priority', 'Story points', 'Sprint', 'Branch', 'Linked pull requests'] },
  ];
  const views = gql(ownerQ('views(first:30){nodes{id name number}}'), { login: owner, n: number }).user.projectV2.views.nodes;
  for (const v of VIEWS) {
    if (views.some((x) => x.name === v.name)) continue;
    const configuration = v.fields.length ? { visibleFieldIds: v.fields.map((f) => field[f]?.id).filter(Boolean) } : undefined;
    // La vue par défaut « View 1 » d'un tableau neuf devient la première vue.
    const blank = views.find((x) => /^View \d+$/.test(x.name));
    if (blank) { views.splice(views.indexOf(blank), 1); gql('mutation($i:UpdateProjectV2ViewInput!){updateProjectV2View(input:$i){clientMutationId}}', { i: { viewId: blank.id, name: v.name, layout: v.layout, filter: v.filter, configuration } }); }
    else {
      const r = gql('mutation($i:CreateProjectV2ViewInput!){createProjectV2View(input:$i){projectV2View{id}}}', { i: { projectId: pid, name: v.name, layout: v.layout, configuration } });
      gql('mutation($i:UpdateProjectV2ViewInput!){updateProjectV2View(input:$i){clientMutationId}}', { i: { viewId: r.createProjectV2View.projectV2View.id, filter: v.filter } });
    }
    console.log(`  + vue ${v.name}`);
  }

  // 4c. Éléments présents dans le tableau
  const items = {};
  for (let after = null; ;) {
    const page = gql(ownerQ(`items(first:100,after:$after){pageInfo{hasNextPage endCursor} nodes{id content{... on Issue{number repository{nameWithOwner}}}
      fieldValues(first:30){nodes{
        ... on ProjectV2ItemFieldSingleSelectValue{optionId field{... on ProjectV2FieldCommon{name}}}
        ... on ProjectV2ItemFieldNumberValue{number field{... on ProjectV2FieldCommon{name}}}
        ... on ProjectV2ItemFieldTextValue{text field{... on ProjectV2FieldCommon{name}}}
        ... on ProjectV2ItemFieldIterationValue{iterationId field{... on ProjectV2FieldCommon{name}}}}}}}`).replace('$n:Int!', '$n:Int!,$after:String'), { login: owner, n: number, after }).user.projectV2.items;
    for (const it of page.nodes) {
      if (it.content?.repository?.nameWithOwner !== repo) continue;
      const vals = {};
      for (const v of it.fieldValues.nodes) if (v.field?.name) vals[v.field.name] = v.optionId ?? v.number ?? v.text ?? v.iterationId;
      items[it.content.number] = { id: it.id, vals };
    }
    if (!page.pageInfo.hasNextPage) break;
    after = page.pageInfo.endCursor;
  }

  const nodeIds = Object.fromEntries(JSON.parse(gh(['issue', 'list', '-R', repo, '--state', 'all', '--limit', '1000', '--json', 'number,id'], { mutate: false })).map((i) => [i.number, i.id]));
  let added = 0;
  for (const num of Object.values(numbers)) {
    if (items[num]) continue;
    const r = gql('mutation($p:ID!,$c:ID!){addProjectV2ItemById(input:{projectId:$p,contentId:$c}){item{id}}}', { p: pid, c: nodeIds[num] });
    items[num] = { id: r.addProjectV2ItemById.item.id, vals: {} };
    added++;
  }
  console.log(`  + ${added} Issue(s) ajoutée(s) au tableau`);

  // 4d. Valeurs attendues pour chaque élément
  const epicStatus = (e) => {
    const ch = data.items.filter((i) => i.epic === e.id);
    if (ch.length && ch.every((i) => i.status === 'done')) return 'done';
    if (ch.some((i) => ['in-progress', 'in-review', 'done'].includes(i.status))) return 'in-progress';
    return ch.some((i) => i.status === 'todo') ? 'todo' : 'backlog';
  };
  const epicOpt = (id) => field.Epic.options.find((o) => o.name.startsWith(`${id} `))?.id;
  const wanted = [];
  const want = (num, fname, kind, value) => {
    if (value === undefined || value === null || !field[fname]) return;
    const it = items[num];
    if (it.vals[fname] === value) return;
    wanted.push({ item: it.id, field: field[fname].id, value: { [kind]: value } });
  };
  for (const it of data.items) {
    const num = numbers[it.id];
    if (!num) continue;
    want(num, 'Status', 'singleSelectOptionId', opt('Status', PROJECT_STATUS[it.status][0]));
    want(num, 'Priority', 'singleSelectOptionId', opt('Priority', data.enums.priority[it.priority]));
    want(num, 'Story points', 'number', it.points ?? null);
    want(num, 'Sprint', 'iterationId', it.sprint ? iterId(data.sprints.find((s) => s.id === it.sprint).title) : null);
    want(num, 'Item type', 'singleSelectOptionId', opt('Item type', data.enums.type[it.type]));
    want(num, 'Component', 'singleSelectOptionId', opt('Component', data.enums.component[it.component].label));
    want(num, 'Epic', 'singleSelectOptionId', epicOpt(it.epic));
    want(num, 'Branch', 'text', it.branch || null);
  }
  for (const e of data.epics) {
    const num = numbers[e.id];
    if (!num) continue;
    want(num, 'Status', 'singleSelectOptionId', opt('Status', PROJECT_STATUS[epicStatus(e)][0]));
    want(num, 'Priority', 'singleSelectOptionId', opt('Priority', data.enums.priority[e.priority]));
    want(num, 'Item type', 'singleSelectOptionId', opt('Item type', data.enums.type.epic));
    want(num, 'Component', 'singleSelectOptionId', opt('Component', data.enums.component[e.component].label));
    want(num, 'Epic', 'singleSelectOptionId', epicOpt(e.id));
  }

  // 4e. Mise à jour groupée (10 champs par requête : au-delà, GitHub renvoie parfois 502)
  for (let i = 0; i < wanted.length; i += 10) {
    const chunk = wanted.slice(i, i + 10);
    const body = chunk.map((w, k) => `m${k}:updateProjectV2ItemFieldValue(input:{projectId:"${pid}",itemId:"${w.item}",fieldId:"${w.field}",value:${JSON.stringify(w.value).replace(/"(\w+)":/g, '$1:')}}){clientMutationId}`).join('\n');
    gql(`mutation{\n${body}\n}`);
  }
  console.log(`  ~ ${wanted.length} valeur(s) de champ mise(s) à jour`);
}

function cmdSync(args) {
  const data = load();
  validateOrDie(data);
  const dryRun = !!args['dry-run'];
  const gh = makeGh(dryRun);
  const repo = args.repo || gh(['repo', 'view', '--json', 'nameWithOwner', '-q', '.nameWithOwner'], { mutate: false });
  const R = ['-R', repo];
  const tmp = mkdtempSync(join(tmpdir(), 'backlog-'));
  const bodyFile = (text, name) => { const f = join(tmp, name); writeFileSync(f, text, 'utf8'); return f; };
  console.log(`→ Dépôt ${repo}${dryRun ? ' (dry-run : aucune modification)' : ''}`);

  try {
    // 1. Labels
    console.log('→ Labels');
    const labels = [
      ...Object.entries(data.enums.type).map(([k, v]) => [`type:${k}`, k === 'bug' ? 'd73a4a' : k === 'epic' ? '3e1f8c' : 'c5def5', v]),
      ...Object.entries(data.enums.priority).map(([k, v]) => [`priority:${k}`, { must: 'b60205', should: 'fbca04', could: '0e8a16', wont: 'cccccc' }[k] || 'ededed', v]),
      ...Object.entries(data.enums.component).map(([k, v]) => [`component:${k}`, v.color, v.label]),
      ...Object.entries(data.enums.status).filter(([k]) => k !== 'done').map(([k, v]) => [`status:${k}`, 'ededed', v]),
      ...(data.grading || []).map((g) => [`grading:${g.id}`, 'f9d0c4', `${g.title} (${g.points} pts)`]),
    ];
    for (const [name, color, desc] of labels) gh(['label', 'create', name, '--color', color, '--description', desc, '--force', ...R]);

    // 2. Milestones (un par sprint)
    console.log('→ Milestones');
    const existingMs = JSON.parse(gh(['api', `repos/${repo}/milestones?state=all&per_page=100`], { mutate: false }) || '[]');
    for (const s of data.sprints) {
      const due = `${s.end}T23:59:59Z`;
      const ms = existingMs.find((m) => m.title === s.title);
      const fields = ['-f', `title=${s.title}`, '-f', `description=${s.goal}`, '-f', `due_on=${due}`];
      if (!ms) gh(['api', '-X', 'POST', `repos/${repo}/milestones`, ...fields, '-f', 'state=open', '--silent']);
      // Les milestones ne sont jamais fermés automatiquement : à clôturer lors de la revue de sprint.
      else if (ms.description !== s.goal || !ms.due_on?.startsWith(s.end)) gh(['api', '-X', 'PATCH', `repos/${repo}/milestones/${ms.number}`, ...fields, '--silent']);
    }

    // 3. Issues existantes (repérées par le marqueur backlog-id)
    const existing = JSON.parse(gh(['issue', 'list', ...R, '--state', 'all', '--limit', '1000', '--json', 'number,title,body,state,labels,milestone,assignees'], { mutate: false }) || '[]');
    const byId = {};
    for (const is of existing) {
      const m = (is.body || '').match(new RegExp(`<!-- ${MARKER}: ([A-Z]+-\\d+)`)) || is.title.match(/^\[([A-Z]+-\d+)\]/);
      if (m) byId[m[1]] = is;
    }
    const numbers = Object.fromEntries(Object.entries(byId).map(([k, v]) => [k, v.number]));
    const logins = Object.fromEntries(data.members.map((m) => [m.id, m.github]));
    const sprintTitle = Object.fromEntries(data.sprints.map((s) => [s.id, s.title]));

    const entries = [
      ...data.items.map((it) => ({ id: it.id, it, labels: [`type:${it.type}`, `priority:${it.priority}`, `component:${it.component}`, ...(it.grading || []).map((g) => `grading:${g}`), ...(it.status !== 'done' ? [`status:${it.status}`] : [])] })),
      ...data.epics.map((e) => ({ id: e.id, epic: e, labels: ['type:epic', `priority:${e.priority}`, `component:${e.component}`] })),
    ];

    // Deux passes : 1) création de toutes les Issues, 2) mise à jour des corps avec les liens #numéro.
    for (const pass of [1, 2]) {
      console.log(`→ Issues (passe ${pass}/2)`);
      for (const en of entries) {
        const src = en.it || en.epic;
        const title = `[${en.id}] ${src.title}`;
        const body = en.it ? issueBody(data, en.it, numbers) : epicBody(data, en.epic, numbers);
        const assignees = en.it ? (en.it.assignees || []).map((a) => logins[a]).filter(Boolean) : [];
        const milestone = en.it?.sprint ? sprintTitle[en.it.sprint] : null;
        const status = en.it ? en.it.status : (data.items.filter((i) => i.epic === en.id).every((i) => i.status === 'done') && data.items.some((i) => i.epic === en.id) ? 'done' : 'open');
        const cur = byId[en.id];

        if (!cur) {
          if (pass === 2) continue;
          const out = gh(['issue', 'create', ...R, '--title', title, '--body-file', bodyFile(body, `${en.id}.md`),
            ...en.labels.flatMap((l) => ['--label', l]), ...assignees.flatMap((a) => ['--assignee', a]),
            ...(milestone ? ['--milestone', milestone] : [])]);
          const num = dryRun ? null : parseInt(out.split('/').pop(), 10);
          if (num) { numbers[en.id] = num; byId[en.id] = { number: num, title, body, state: 'OPEN', labels: en.labels.map((name) => ({ name })), milestone: milestone ? { title: milestone } : null, assignees: assignees.map((login) => ({ login })) }; }
          console.log(`  + ${title}${num ? ` (#${num})` : ''}`);
          if (status === 'done' && num) { gh(['issue', 'close', String(num), ...R, '--reason', 'completed']); byId[en.id].state = 'CLOSED'; }
          continue;
        }

        const curLabels = cur.labels.map((l) => l.name);
        const addL = en.labels.filter((l) => !curLabels.includes(l));
        const rmL = curLabels.filter((l) => MANAGED_PREFIXES.some((p) => l.startsWith(p)) && !en.labels.includes(l));
        const curAss = (cur.assignees || []).map((a) => a.login);
        const addA = assignees.filter((a) => !curAss.includes(a));
        const edit = [];
        if (cur.title !== title) edit.push('--title', title);
        if ((cur.body || '').trim() !== body.trim()) edit.push('--body-file', bodyFile(body, `${en.id}.md`));
        if (addL.length) edit.push('--add-label', addL.join(','));
        if (rmL.length) edit.push('--remove-label', rmL.join(','));
        if (addA.length) edit.push('--add-assignee', addA.join(','));
        if (milestone && cur.milestone?.title !== milestone) edit.push('--milestone', milestone);
        if (edit.length) {
          gh(['issue', 'edit', String(cur.number), ...R, ...edit]);
          console.log(`  ~ #${cur.number} ${title}`);
          Object.assign(cur, { title, body, labels: en.labels.map((name) => ({ name })) });
        }
        if (status === 'done' && cur.state === 'OPEN') { gh(['issue', 'close', String(cur.number), ...R, '--reason', 'completed']); cur.state = 'CLOSED'; console.log(`  ✓ #${cur.number} fermée`); }
        if (status !== 'done' && cur.state === 'CLOSED') { gh(['issue', 'reopen', String(cur.number), ...R]); cur.state = 'OPEN'; console.log(`  ↺ #${cur.number} rouverte`); }
      }
    }

    // 4. Hiérarchie : chaque élément devient sous-issue de son épic ; dépendances « bloqué par »
    syncRelations(gh, data, repo, numbers, dryRun);

    // 5. Tableau GitHub Projects : ajout des Issues et remplissage des champs
    if (args.project) syncProject(gh, data, repo, args.owner || repo.split('/')[0], Number(args.project), numbers, dryRun);
    console.log('✔ Synchronisation terminée');
  } finally {
    rmSync(tmp, { recursive: true, force: true });
  }
}

// ---------------------------------------------------------------- main

const args = parseArgs(process.argv.slice(2));
const cmd = args._[0];
switch (cmd) {
  case 'validate': { const e = validate(load()); if (e.length) die(`backlog.json invalide :\n  - ${e.join('\n  - ')}`); console.log('✔ backlog.json valide'); break; }
  case 'render': { const d = load(); validateOrDie(d); renderAll(d); break; }
  case 'add': cmdAdd(args); renderAll(load()); break;
  case 'set': cmdSet(args); break;
  case 'add-member': cmdAddMember(args); renderAll(load()); break;
  case 'sync': cmdSync(args); break;
  default:
    console.log('Commandes : validate | render | add | set | add-member | sync [--dry-run] [--repo owner/name] [--project N --owner LOGIN]');
    process.exit(cmd ? 1 : 0);
}
