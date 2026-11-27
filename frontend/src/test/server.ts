import { setupServer } from 'msw/node'

/** Serveur MSW : chaque test déclare les réponses de l'API dont il a besoin (server.use). */
export const server = setupServer()

export const API = 'http://localhost:8083/api/v1'
