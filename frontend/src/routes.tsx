import { lazy } from 'react'
import { createBrowserRouter } from 'react-router'
import { Layout } from './components/Layout'
import { NotFoundPage, RouteErrorPage } from './components/ErrorPages'

// Chaque page est un chunk séparé, chargé à la demande
const DashboardPage = lazy(() => import('./features/dashboard/DashboardPage'))
const EquipmentListPage = lazy(() => import('./features/equipments/EquipmentListPage'))
const EquipmentDetailPage = lazy(() => import('./features/equipments/EquipmentDetailPage'))
const ExpiredWarrantiesPage = lazy(() => import('./features/warranty/ExpiredWarrantiesPage'))
const EmployeeListPage = lazy(() => import('./features/employees/EmployeeListPage'))
const EmployeeDetailPage = lazy(() => import('./features/employees/EmployeeDetailPage'))
const AssignmentListPage = lazy(() => import('./features/assignments/AssignmentListPage'))
const InterventionListPage = lazy(() => import('./features/maintenance/InterventionListPage'))
const InterventionDetailPage = lazy(() => import('./features/maintenance/InterventionDetailPage'))
const MyEquipmentsPage = lazy(() => import('./features/portal/MyEquipmentsPage'))
const MyTicketsPage = lazy(() => import('./features/portal/MyTicketsPage'))

export const router = createBrowserRouter([
  {
    path: '/',
    element: <Layout />,
    errorElement: <RouteErrorPage />,
    children: [
      { index: true, element: <DashboardPage /> },
      { path: 'equipments', element: <EquipmentListPage /> },
      { path: 'equipments/:id', element: <EquipmentDetailPage /> },
      { path: 'warranties', element: <ExpiredWarrantiesPage /> },
      { path: 'employees', element: <EmployeeListPage /> },
      { path: 'employees/:id', element: <EmployeeDetailPage /> },
      { path: 'assignments', element: <AssignmentListPage /> },
      { path: 'interventions', element: <InterventionListPage /> },
      { path: 'interventions/:id', element: <InterventionDetailPage /> },
      { path: 'me/equipments', element: <MyEquipmentsPage /> },
      { path: 'me/tickets', element: <MyTicketsPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
])
