package com.assetpilot.reporting.rebuild;

import com.assetpilot.reporting.projection.ProjectionStatusRepository;
import com.assetpilot.reporting.projection.ProjectionStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Base neuve (aucun événement projeté) : reconstruction au démarrage depuis le journal d'audit,
 * pour que le tableau de bord ne commence pas vide. Un échec n'empêche pas le service de démarrer.
 */
@Component
@ConditionalOnProperty(name = "assetpilot.reporting.rebuild-on-startup", havingValue = "true")
public class StartupRebuild {

    private static final Logger log = LoggerFactory.getLogger(StartupRebuild.class);

    private final ProjectionRebuilder rebuilder;
    private final ProjectionStatusRepository status;

    public StartupRebuild(ProjectionRebuilder rebuilder, ProjectionStatusRepository status) {
        this.rebuilder = rebuilder;
        this.status = status;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void rebuildIfEmpty() {
        boolean empty = status.findById(ProjectionStatus.ID).map(s -> s.getEventsApplied() == 0).orElse(true);
        if (!empty) {
            return;
        }
        try {
            rebuilder.rebuild();
        } catch (RuntimeException e) {
            log.warn("Reconstruction au démarrage impossible ({}) : les projections se rempliront au fil des événements",
                    e.getMessage());
        }
    }
}
