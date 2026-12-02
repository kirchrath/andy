import type { RouteObject } from 'react-router';

import { AppLayout } from './layout';
import {
  ALERT_PATH,
  APPOINTMENT_PATH,
  AREAS,
  INVOICE_PATH,
  NEW_PROJECT_PATH,
  NOTE_PATH,
  PATHS,
  PROJECT_PATH,
  TASK_PATH,
} from './navigation';
import {
  AlertDetailPage,
  AlertListPage,
  AppointmentDetailPage,
  AppointmentsPage,
  AskPage,
  ComingSoonPage,
  FinancePage,
  InvoiceDetailPage,
  GraphPage,
  KafkaSourcesPage,
  NoteDetailPage,
  NoteListPage,
  ProjectDetailPage,
  ProjectListPage,
  ProjectNewPage,
  QuickInputPage,
  SettingsPage,
  TaskDetailPage,
  TaskListPage,
} from './pages';

export const routes: RouteObject[] = [
  {
    element: <AppLayout />,
    children: [
      { path: PATHS.quickInput, element: <QuickInputPage /> },
      { path: PATHS.ask, element: <AskPage /> },
      { path: PATHS.projects, element: <ProjectListPage /> },
      { path: NEW_PROJECT_PATH, element: <ProjectNewPage /> },
      { path: PROJECT_PATH, element: <ProjectDetailPage /> },
      { path: PATHS.tasks, element: <TaskListPage /> },
      { path: TASK_PATH, element: <TaskDetailPage /> },
      { path: PATHS.notes, element: <NoteListPage /> },
      { path: NOTE_PATH, element: <NoteDetailPage /> },
      { path: PATHS.alerts, element: <AlertListPage /> },
      { path: ALERT_PATH, element: <AlertDetailPage /> },
      { path: PATHS.finance, element: <FinancePage /> },
      { path: INVOICE_PATH, element: <InvoiceDetailPage /> },
      { path: PATHS.kafka, element: <KafkaSourcesPage /> },
      { path: PATHS.graph, element: <GraphPage /> },
      { path: PATHS.settings, element: <SettingsPage /> },
      { path: PATHS.calendar, element: <AppointmentsPage /> },
      { path: APPOINTMENT_PATH, element: <AppointmentDetailPage /> },
      ...AREAS.filter(({ available }) => !available).map((definition) => ({
        path: PATHS[definition.area],
        element: <ComingSoonPage {...definition} />,
      })),
    ],
  },
];
