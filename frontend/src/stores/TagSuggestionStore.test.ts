import { describe, expect, it } from 'vitest';

import {
  fakeAndyAlertClient,
  fakeAndyAppointmentClient,
  fakeAndyContractClient,
  fakeAndyInvoiceClient,
  fakeAndyNoteClient,
  fakeAndyTaskClient,
} from '../test';
import { TagSuggestionStore } from './TagSuggestionStore';

function createStore() {
  const andyTask = fakeAndyTaskClient(undefined, undefined, undefined, ['urgent', 'home']);
  const andyNote = fakeAndyNoteClient(undefined, undefined, ['idea']);
  const andyAppointment = fakeAndyAppointmentClient(undefined, undefined, ['doctor']);
  const andyAlert = fakeAndyAlertClient(undefined, undefined, ['db']);
  const andyInvoice = fakeAndyInvoiceClient(undefined, undefined, ['tax']);
  const andyContract = fakeAndyContractClient(undefined, undefined, ['rent']);
  const store = new TagSuggestionStore({
    taskClient: andyTask.client,
    noteClient: andyNote.client,
    appointmentClient: andyAppointment.client,
    alertClient: andyAlert.client,
    invoiceClient: andyInvoice.client,
    contractClient: andyContract.client,
  });
  return { store, andyTask, andyNote, andyAppointment, andyAlert, andyInvoice, andyContract };
}

describe('TagSuggestionStore', () => {
  it('that nothing is loaded at the start should result into no tags', () => {
    // given
    const { store } = createStore();

    // then
    expect(store.tagsOf('tasks')).toEqual([]);
    expect(store.tagsOf('alerts')).toEqual([]);
  });

  it('that loading each kind should result into the tags of its service', async () => {
    // given
    const { store } = createStore();

    // when
    await store.load('tasks');
    await store.load('notes', { area: ['WORK'] });
    await store.load('appointments');
    await store.load('alerts');

    // then
    expect(store.tagsOf('tasks')).toEqual(['urgent', 'home']);
    expect(store.tagsOf('notes')).toEqual(['idea']);
    expect(store.tagsOf('appointments')).toEqual(['doctor']);
    expect(store.tagsOf('alerts')).toEqual(['db']);
  });

  it('that the tags of all kinds should result into one sorted list without duplicates', async () => {
    // given
    const { store } = createStore();

    // when
    await store.load('tasks');
    await store.load('notes');
    await store.load('alerts');

    // then
    expect(store.allTags).toEqual(['db', 'home', 'idea', 'urgent']);
  });

  it('that a failing load should result into the tags known so far', async () => {
    // given
    const { store, andyTask } = createStore();
    await store.load('tasks');
    andyTask.GET.mockRejectedValue(new Error('offline'));
    const failing = new TagSuggestionStore({
      taskClient: { GET: () => Promise.reject(new Error('offline')) } as never,
      noteClient: { GET: () => Promise.resolve({ data: undefined }) } as never,
      appointmentClient: {} as never,
      alertClient: {} as never,
      invoiceClient: {} as never,
      contractClient: {} as never,
    });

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
