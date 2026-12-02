import { describe, expect, it, vi } from 'vitest';

import type { AskEvent, AskProposalDto, AskRequestDto, AskStreamer } from '../api';
import { fakeAndyAskClient, fakeAskStreamer } from '../test';
import type { AskProposalExecutor, ProposalResult } from './AskProposalExecutor';
import { AskStore } from './AskStore';
import { LifeAreaStore } from './LifeAreaStore';

const PROPOSAL: AskProposalDto = { type: 'CREATE', text: 'Call the tax adviser' };
const ANSWER: AskEvent[] = [
  { type: 'step', tool: 'searchElements', arguments: { text: 'tax' }, found: 2 },
  { type: 'text', text: 'Two ' },
  { type: 'text', text: 'tasks.' },
  { type: 'sources', sources: [{ id: 't1', kind: 'TASK', title: 'Pay' }] },
  { type: 'proposal', proposal: PROPOSAL },
  { type: 'done', toolCallsLimited: true },
];

function executorOf(result: ProposalResult = { ok: true, path: '/tasks/t1' }) {
  const execute = vi.fn(() => Promise.resolve(result));
  return { execute, executor: { execute } as unknown as AskProposalExecutor };
}

function createStore({
  events = ANSWER,
  status = { configured: true },
  streamer = fakeAskStreamer(events).streamer as AskStreamer,
  result,
  area = 'WORK',
}: {
  events?: AskEvent[];
  status?: { configured: boolean };
  streamer?: AskStreamer;
  result?: ProposalResult;
  area?: 'PERSONAL' | 'WORK' | 'ALL';
} = {}) {
  const lifeAreaStore = new LifeAreaStore();
  lifeAreaStore.changeFilter(area);
  const ask = fakeAndyAskClient(status);
  const { execute, executor } = executorOf(result);
  const store = new AskStore(ask.client, streamer, executor, lifeAreaStore);
  return { store, ask, execute, lifeAreaStore };
}

function pending() {
  let finish: () => void = () => undefined;
  const gate = new Promise<void>((resolve) => {
    finish = resolve;
  });
  return { gate, finish };
}

describe('AskStore', () => {
  it('that asking should stream the answer into a message with its steps, sources, proposal and end', async () => {
    // given
    const streaming = fakeAskStreamer(ANSWER);
    const { store } = createStore({ streamer: streaming.streamer });
    await store.open();

    // when
    await store.ask('  What is due?  ');

    // then
    expect(streaming.requests).toEqual([{ area: 'WORK', messages: [{ role: 'USER', content: 'What is due?' }] }]);
    expect(store.messages).toHaveLength(2);
    expect(store.messages[0]).toMatchObject({ role: 'USER', text: 'What is due?', state: 'done' });
    expect(store.messages[1]).toMatchObject({
      role: 'ASSISTANT',
      text: 'Two tasks.',
      state: 'done',
      limited: true,
      errorCode: null,
      sources: [{ id: 't1', kind: 'TASK', title: 'Pay' }],
      steps: [{ type: 'step', tool: 'searchElements', arguments: { text: 'tax' }, found: 2 }],
    });
    expect(store.messages[1]?.proposals).toMatchObject([{ proposal: PROPOSAL, state: 'open', path: null }]);
    expect(store.busy).toBe(false);
  });

  it('that a follow-up question should carry the finished messages of the conversation', async () => {
    // given
    const streaming = fakeAskStreamer([
      { type: 'text', text: 'Answer' },
      { type: 'done', toolCallsLimited: false },
    ]);
    const { store } = createStore({ streamer: streaming.streamer });
    await store.ask('First');

    // when
    await store.ask('Second');

    // then
    expect(streaming.requests[1]).toEqual({
      area: 'WORK',
      messages: [
        { role: 'USER', content: 'First' },
        { role: 'ASSISTANT', content: 'Answer' },
        { role: 'USER', content: 'Second' },
      ],
    });
  });

  it('that an error event should end the message with its code and leave it out of the next question', async () => {
    // given
    const streaming = fakeAskStreamer([{ type: 'error', code: 'NO_TOOL_SUPPORT', message: 'no tools' }]);
    const { store } = createStore({ streamer: streaming.streamer });

    // when
    await store.ask('First');
    await store.ask('Second');

    // then
    expect(store.messages[1]).toMatchObject({ state: 'error', errorCode: 'NO_TOOL_SUPPORT' });
    expect(streaming.requests[1]?.messages).toEqual([
      { role: 'USER', content: 'First' },
      { role: 'USER', content: 'Second' },
    ]);
  });

  it('that a stream that ends without done or error should result into a failed message', async () => {
    // given
    const { store } = createStore({ streamer: fakeAskStreamer([{ type: 'text', text: 'Hal' }]).streamer });

    // when
    await store.ask('Question');

    // then
    expect(store.messages[1]).toMatchObject({ state: 'error', errorCode: 'FAILED', text: 'Hal' });
  });

  it('that a failing stream should result into a failed message and a cancelled one into a cancelled message', async () => {
    // given
    const failing: AskStreamer = () => {
      // eslint-disable-next-line require-yield
      return (async function* () {
        await Promise.resolve();
        throw new Error('refused');
      })();
    };
    const { store } = createStore({ streamer: failing });
    const gate = pending();
    const slow: AskStreamer = (_request, signal) =>
      (async function* () {
        await gate.gate;
        signal.throwIfAborted();
        yield { type: 'done', toolCallsLimited: false };
      })();
    const { store: slowStore } = createStore({ streamer: slow });

    // when
    await store.ask('Question');
    const asking = slowStore.ask('Question');
    slowStore.cancel();
    gate.finish();
    await asking;

    // then
    expect(store.messages[1]).toMatchObject({ state: 'error', errorCode: 'FAILED' });
    expect(slowStore.messages[1]).toMatchObject({ state: 'cancelled', errorCode: null });
    expect(slowStore.busy).toBe(false);
  });

  it('that asking while an answer streams or with an empty question or without an area should do nothing', async () => {
    // given
    const gate = pending();
    const slow: AskStreamer = () =>
      (async function* () {
        await gate.gate;
        yield { type: 'done', toolCallsLimited: false };
      })();
    const { store } = createStore({ streamer: slow });
    const { store: noArea, ask: noAreaAsk } = createStore({ area: 'ALL' });

    // when
    const first = store.ask('One');
    await store.ask('Two');
    await store.ask('  ');
    await noArea.ask('Question');
    gate.finish();
    await first;

    // then
    expect(store.messages.map((message) => message.text)).toEqual(['One', '']);
    expect(noArea.messages).toEqual([]);
    expect(noAreaAsk.GET).not.toHaveBeenCalled();
  });

  it('that the status should tell whether the area has an AI provider', async () => {
    // given
    const configured = createStore();
    const notConfigured = createStore({ status: { configured: false } });

    // when
    await configured.store.open();
    await notConfigured.store.open();
    await notConfigured.store.ask('Question');

    // then
    expect(configured.store.status).toBe('ready');
    expect(configured.ask.GET).toHaveBeenCalledWith('/ask/status', { params: { query: { area: 'WORK' } } });
    expect(notConfigured.store.status).toBe('notConfigured');
    expect(notConfigured.store.canAsk).toBe(false);
    expect(notConfigured.store.messages).toEqual([]);
  });

  it('that a failing status request should result into the failed status', async () => {
    // given
    const { store, ask } = createStore();
    ask.GET.mockRejectedValueOnce(new Error('down'));
    const { store: withoutData, ask: noData } = createStore();
    noData.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });

    // when
    await store.open();
    await withoutData.open();

    // then
    expect(store.status).toBe('failed');
    expect(withoutData.status).toBe('failed');
  });

  it('that all shown areas should need a choice of the area and the choice should be used', async () => {
    // given
    const streaming = fakeAskStreamer();
    const { store, ask } = createStore({ area: 'ALL', streamer: streaming.streamer });

    // when
    await store.open();
    const before = { area: store.area, needsArea: store.needsArea, status: store.status };
    store.chooseArea('PERSONAL');
    await store.loadStatus();
    await store.ask('Question');

    // then
    expect(before).toEqual({ area: null, needsArea: true, status: 'unknown' });
    expect(store.area).toBe('PERSONAL');
    expect(store.needsArea).toBe(false);
    expect(ask.GET).toHaveBeenCalledWith('/ask/status', { params: { query: { area: 'PERSONAL' } } });
    expect((streaming.requests[0] as AskRequestDto).area).toBe('PERSONAL');
  });

  it('that another area should start a new conversation and check the status while the page is open', async () => {
    // given
    const { store, ask, lifeAreaStore } = createStore();
    await store.open();
    await store.ask('Question');
    ask.GET.mockClear();

    // when
    lifeAreaStore.changeFilter('PERSONAL');

    // then
    expect(store.messages).toEqual([]);
    expect(ask.GET).toHaveBeenCalledWith('/ask/status', { params: { query: { area: 'PERSONAL' } } });
  });

  it('that another area while the page is closed should only start a new conversation', async () => {
    // given
    const { store, ask, lifeAreaStore } = createStore();
    await store.open();
    await store.ask('Question');
    store.close();
    ask.GET.mockClear();

    // when
    lifeAreaStore.changeFilter('PERSONAL');

    // then
    expect(store.messages).toEqual([]);
    expect(ask.GET).not.toHaveBeenCalled();
  });

  it('that a status that arrives after the area changed should be ignored', async () => {
    // given
    const { store, ask, lifeAreaStore } = createStore();
    let answer: (value: never) => void = () => undefined;
    ask.GET.mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          answer = resolve;
        }),
    );
    const loading = store.loadStatus();

    // when
    lifeAreaStore.changeFilter('PERSONAL');
    answer({ data: { configured: false }, error: undefined, response: new Response() } as never);
    await loading;

    // then
    expect(store.status).toBe('unknown');
  });

  it('that a new conversation should stop the answer and clear the messages', async () => {
    // given
    const gate = pending();
    const slow: AskStreamer = (_request, signal) =>
      (async function* () {
        await gate.gate;
        signal.throwIfAborted();
        yield { type: 'done', toolCallsLimited: false };
      })();
    const { store } = createStore({ streamer: slow });
    const asking = store.ask('Question');

    // when
    store.reset();
    gate.finish();
    await asking;

    // then
    expect(store.messages).toEqual([]);
    expect(store.busy).toBe(false);
  });

  it('that events that arrive after a new conversation was started should be ignored', async () => {
    // given
    const gate = pending();
    const late: AskStreamer = () =>
      (async function* () {
        await gate.gate;
        yield { type: 'text', text: 'Late' };
        yield { type: 'done', toolCallsLimited: false };
      })();
    const { store } = createStore({ streamer: late });
    const asking = store.ask('Question');

    // when
    store.reset();
    gate.finish();
    await asking;

    // then
    expect(store.messages).toEqual([]);
  });

  it('that cancelling without an answer streaming should do nothing', () => {
    // given
    const { store } = createStore();

    // when / then
    expect(() => {
      store.cancel();
    }).not.toThrow();
  });

  it('that a proposal should be changeable and confirmable and then show where to see the result', async () => {
    // given
    const { store, execute } = createStore({ result: { ok: true, path: '/' } });
    await store.ask('Question');
    const card = store.messages[1]?.proposals[0];
    if (card === undefined) {
      throw new Error('no card');
    }

    // when
    store.updateProposal(card.id, { text: 'Call the tax adviser on Friday' });
    await store.applyProposal(card.id);

    // then
    expect(execute).toHaveBeenCalledWith({ type: 'CREATE', text: 'Call the tax adviser on Friday' }, 'WORK');
    expect(card).toMatchObject({ state: 'done', path: '/' });
  });

  it('that the project of a proposal should be changeable and removable while it is open', async () => {
    // given
    const { store } = createStore({
      events: [{ type: 'proposal', proposal: { type: 'SET_PROJECT', projectId: 'p1', projectName: 'Move' } }],
    });
    await store.ask('Question');
    const card = store.messages[1]?.proposals[0];
    if (card === undefined) {
      throw new Error('no card');
    }

    // when
    store.changeProposalProject(card.id, 'p2');
    const changed = { ...card.proposal };
    store.changeProposalProject(card.id, undefined);
    const removed = { ...card.proposal };
    store.discardProposal(card.id);
    store.changeProposalProject(card.id, 'p3');
    store.changeProposalProject(999, 'p3');

    // then
    expect(changed).toEqual({ type: 'SET_PROJECT', projectId: 'p2' });
    expect(removed).toEqual({ type: 'SET_PROJECT' });
    expect(card.proposal).toEqual({ type: 'SET_PROJECT' });
  });

  it('that a proposal that could not be executed should show a conflict or a failure and stay confirmable no more', async () => {
    // given
    const conflict = createStore({ result: { ok: false, conflict: true } });
    const failed = createStore({ result: { ok: false, conflict: false } });
    await conflict.store.ask('Question');
    await failed.store.ask('Question');
    const conflictCard = conflict.store.messages[1]?.proposals[0];
    const failedCard = failed.store.messages[1]?.proposals[0];

    // when
    await conflict.store.applyProposal(conflictCard?.id ?? 0);
    await failed.store.applyProposal(failedCard?.id ?? 0);
    await failed.store.applyProposal(failedCard?.id ?? 0);

    // then
    expect(conflictCard).toMatchObject({ state: 'conflict', path: null });
    expect(failedCard).toMatchObject({ state: 'failed', path: null });
    expect(failed.execute).toHaveBeenCalledTimes(1);
  });

  it('that a discarded proposal should not be changed or executed and unknown cards should be ignored', async () => {
    // given
    const { store, execute } = createStore();
    await store.ask('Question');
    const card = store.messages[1]?.proposals[0];
    if (card === undefined) {
      throw new Error('no card');
    }

    // when
    store.discardProposal(card.id);
    store.updateProposal(card.id, { text: 'Changed' });
    await store.applyProposal(card.id);
    store.discardProposal(999);
    store.updateProposal(999, { text: 'Changed' });
    await store.applyProposal(999);

    // then
    expect(card).toMatchObject({ state: 'discarded', proposal: PROPOSAL });
    expect(execute).not.toHaveBeenCalled();
  });

  it('that applying a proposal without an area should do nothing', async () => {
    // given
    const { store, execute, lifeAreaStore } = createStore();
    await store.ask('Question');
    const card = store.messages[1]?.proposals[0];
    lifeAreaStore.changeFilter('ALL');

    // when
    await store.applyProposal(card?.id ?? 0);

    // then
    expect(execute).not.toHaveBeenCalled();
  });
});
