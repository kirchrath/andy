import { describe, expect, it } from 'vitest';

import type { AppointmentListItemDto, TaskListItemDto } from '../api';
import { groupByDay } from './appointmentDates';
import { withTasks } from './calendarEntries';

function local(day: number, hours = 0): string {
  return new Date(2026, 10, day, hours).toISOString();
}

function appointment(id: string, day: number): AppointmentListItemDto {
  return {
    area: 'PERSONAL',
    tags: [],
    id,
    title: id,
    start: local(day, 9),
    allDay: false,
    status: 'SCHEDULED',
    edited: false,
  };
}

function task(id: string, dueDate: string | undefined): TaskListItemDto {
  return {
    area: 'PERSONAL',
    tags: [],
    id,
    title: id,
    ...(dueDate === undefined ? {} : { dueDate }),
    priority: 'NORMAL',
    status: 'OPEN',
    edited: false,
  };
}

describe('withTasks', () => {
  it('that tasks should result into entries on their days after the appointments, sorted by day', () => {
    // given
    const days = groupByDay([appointment('a26', 26), appointment('a28', 28)]);
    const tasks = [
      task('late', local(26, 17)),
      task('none', undefined),
      task('early', local(26, 8)),
      task('t27', local(27)),
    ];

    // when
    const merged = withTasks(days, tasks);

    // then
    expect(merged.map(({ day }) => day.getDate())).toEqual([26, 27, 28]);
    expect(
      merged[0]?.entries.map((entry) => (entry.kind === 'task' ? entry.task.id : entry.entry.appointment.id)),
    ).toEqual(['a26', 'early', 'late']);
    expect(merged[1]?.entries).toHaveLength(1);
    expect(merged[2]?.entries[0]?.kind).toBe('appointment');
  });

  it('that no appointments and no tasks should result into no days', () => {
    // when / then
    expect(withTasks([], [])).toEqual([]);
  });
});
