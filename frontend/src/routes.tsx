import { Navigate, type RouteObject } from 'react-router';

import { AppLayout } from './layout';
import {
  APPOINTMENT_PATH,
  CONTRACT_PATH,
  CONTRACTS_PATH,
  INVOICE_PATH,
  INVOICES_PATH,
  NEW_CONTRACT_PATH,
  NEW_INVOICE_PATH,
  NEW_PROJECT_PATH,
  NOTE_PATH,
  PATHS,
  PROJECT_PATH,
  TASK_PATH,
} from './navigation';
import {
  AppointmentDetailPage,
  AppointmentsPage,
  ContractDetailPage,
  ContractListPage,
  ContractNewPage,
  InvoiceDetailPage,
  InvoiceListPage,
  InvoiceNewPage,
  GraphPage,
  NoteDetailPage,
  NoteListPage,
  ProjectDetailPage,
  ProjectListPage,
  ProjectNewPage,
  QuickInputPage,
  ShoppingPage,
  TaskDetailPage,
  TaskListPage,
} from './pages';

export const routes: RouteObject[] = [
  {
    element: <AppLayout />,
    children: [
      { path: PATHS.quickInput, element: <QuickInputPage /> },
      { path: PATHS.projects, element: <ProjectListPage /> },
      { path: NEW_PROJECT_PATH, element: <ProjectNewPage /> },
      { path: PROJECT_PATH, element: <ProjectDetailPage /> },
      { path: PATHS.tasks, element: <TaskListPage /> },
      { path: TASK_PATH, element: <TaskDetailPage /> },
      { path: PATHS.notes, element: <NoteListPage /> },
      { path: NOTE_PATH, element: <NoteDetailPage /> },
      { path: PATHS.shopping, element: <ShoppingPage /> },
      { path: PATHS.graph, element: <GraphPage /> },
      { path: PATHS.calendar, element: <AppointmentsPage /> },
      { path: APPOINTMENT_PATH, element: <AppointmentDetailPage /> },
      { path: PATHS.finance, element: <Navigate to={CONTRACTS_PATH} replace /> },
      { path: CONTRACTS_PATH, element: <ContractListPage /> },
      { path: NEW_CONTRACT_PATH, element: <ContractNewPage /> },
      { path: CONTRACT_PATH, element: <ContractDetailPage /> },
      { path: INVOICES_PATH, element: <InvoiceListPage /> },
      { path: NEW_INVOICE_PATH, element: <InvoiceNewPage /> },
      { path: INVOICE_PATH, element: <InvoiceDetailPage /> },
    ],
  },
];
