import type { AppointmentListItemDto, TaskListItemDto } from '../api';
import { type AppointmentDay, startOfDay } from './appointmentDates';

/** A task with its due date, the only kind of task the calendar shows. */
export type DueTask = TaskListItemDto & { dueDate: string };

/** What the calendar shows on a day: an appointment or a task that is due. */
export type CalendarEntry =
  { kind: 'appointment'; entry: AppointmentDay<AppointmentListItemDto> } | { kind: 'task'; task: DueTask };

export interface CalendarDay {
  day: Date;
  entries: CalendarEntry[];
}

/** The days of the appointments plus the tasks due on them; on every day the appointments come first. */
export function withTasks(
  days: readonly { day: Date; entries: AppointmentDay<AppointmentListItemDto>[] }[],
  tasks: readonly TaskListItemDto[],
): CalendarDay[] {
  const merged = new Map<number, CalendarDay>();
  for (const { day, entries } of days) {
    merged.set(day.getTime(), { day, entries: entries.map((entry) => ({ kind: 'appointment', entry })) });
  }
  const due = tasks
    .filter((task): task is DueTask => task.dueDate !== undefined)
    .sort((a, b) => new Date(a.dueDate).getTime() - new Date(b.dueDate).getTime());
  for (const task of due) {
    const day = startOfDay(new Date(task.dueDate));
    const group = merged.get(day.getTime()) ?? { day, entries: [] };
    group.entries.push({ kind: 'task', task });
    merged.set(day.getTime(), group);
  }
  return [...merged.values()].sort((a, b) => a.day.getTime() - b.day.getTime());
}
