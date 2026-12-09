import type { RouteObject } from 'react-router';

import { AppLayout } from './layout';
import { APPOINTMENT_PATH, AREAS, NEW_PROJECT_PATH, NOTE_PATH, PATHS, PROJECT_PATH, TASK_PATH } from './navigation';
import {
  AppointmentDetailPage,
  AppointmentsPage,
  ComingSoonPage,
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
      ...AREAS.filter(({ available }) => !available).map((definition) => ({
        path: PATHS[definition.area],
        element: <ComingSoonPage {...definition} />,
      })),
    ],
  },
];
