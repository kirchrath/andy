import { describe, expect, it } from 'vitest';

import { combineClients, fakeAndyAppointmentClient, fakeAndyNoteClient, fakeAndyTaskClient } from '../test';
import { TagSuggestionStore } from './TagSuggestionStore';

function createStore() {
  const andyTask = fakeAndyTaskClient(undefined, undefined, undefined, ['urgent', 'home']);
  const andyNote = fakeAndyNoteClient(undefined, undefined, ['idea']);
  const andyAppointment = fakeAndyAppointmentClient(undefined, undefined, ['doctor']);
  const store = new TagSuggestionStore(
    combineClients({ '/tasks': andyTask, '/notes': andyNote, '/appointments': andyAppointment }),
  );
  return { store, andyTask, andyNote, andyAppointment };
}

describe('TagSuggestionStore', () => {
  it('that nothing is loaded at the start should result into no tags', () => {
    // given
    const { store } = createStore();

    // then
    expect(store.tagsOf('tasks')).toEqual([]);
    expect(store.tagsOf('appointments')).toEqual([]);
  });

  it('that loading each kind should result into the tags of its service', async () => {
    // given
    const { store } = createStore();

    // when
    await store.load('tasks');
    await store.load('notes');
    await store.load('appointments');

    // then
    expect(store.tagsOf('tasks')).toEqual(['urgent', 'home']);
    expect(store.tagsOf('notes')).toEqual(['idea']);
    expect(store.tagsOf('appointments')).toEqual(['doctor']);
  });

  it('that the tags of all kinds should result into one sorted list without duplicates', async () => {
    // given
    const { store } = createStore();

    // when
    await store.load('tasks');
    await store.load('notes');
    await store.load('appointments');

    // then
    expect(store.allTags).toEqual(['doctor', 'home', 'idea', 'urgent']);
  });

  it('that a failing load should result into the tags known so far', async () => {
    // given
    const { store } = createStore();
    await store.load('tasks');
    const failing = new TagSuggestionStore({
      GET: (path: string) =>
        path === '/tasks/tags' ? Promise.reject(new Error('offline')) : Promise.resolve({ data: undefined }),
    } as never);

    // when
    await failing.load('tasks');
    await failing.load('notes');
    await store.load('tasks');

    // then
    expect(failing.tagsOf('tasks')).toEqual([]);
    expect(failing.tagsOf('notes')).toEqual([]);
    expect(store.tagsOf('tasks')).toEqual(['urgent', 'home']);
  });
});
