import { isEditing, listItems, listRoot, selectedItem } from './inbox';

function page(html: string): Document {
  return new DOMParser().parseFromString(`<body>${html}</body>`, 'text/html');
}

const LIST = `
  <div aria-label="Nachrichtenliste">
    <div role="option" data-convid="c2" aria-label="Ungelesen Rechnung">Rechnung 4711 <b>Pay</b></div>
    <div role="option" data-convid="c1" aria-selected="true">Meeting</div>
    <div role="option" data-convid="c3"><span data-is-unread="true">Ohne Konversation</span></div>
  </div>`;

describe('listItems', () => {
  it('that a list should result into its entries with id and unread state, newest first', () => {
    // when
    const items = listItems(page(LIST));

    // then
    expect(items.map((item) => item.id)).toEqual(['c2|Rechnung 4711 Pay', 'c1|Meeting', 'c3|Ohne Konversation']);
    expect(items.map((item) => item.unread)).toEqual([true, false, true]);
  });

  it('that entries without conversation id should still be found by the general selector', () => {
    // when
    const items = listItems(page('<div aria-label="Message list"><div role="option">Hello</div></div>'));

    // then
    expect(items.map((item) => item.id)).toEqual(['|Hello']);
  });

  it('that no list should result into no entries', () => {
    expect(listItems(page('<div>Nothing</div>'))).toEqual([]);
    expect(listItems(page('<div aria-label="Message list"></div>'))).toEqual([]);
  });
});

describe('listRoot', () => {
  it('that a list should be found and no list should result into undefined', () => {
    expect(listRoot(page(LIST))).toBeDefined();
    expect(listRoot(page('<p>none</p>'))).toBeUndefined();
  });
});

describe('selectedItem', () => {
  it('that the entry in the reading pane should be found', () => {
    expect(selectedItem(page(LIST))?.textContent).toBe('Meeting');
  });

  it('that no selected entry or no list should result into undefined', () => {
    expect(selectedItem(page('<div aria-label="Message list"><div role="option">A</div></div>'))).toBeUndefined();
    expect(selectedItem(page('<p>none</p>'))).toBeUndefined();
    expect(selectedItem(page('<div aria-label="Message list"><svg aria-selected="true"></svg></div>'))).toBeUndefined();
  });
});

describe('isEditing', () => {
  it('that typing in a field or an editable area should result into editing', () => {
    // given
    document.body.innerHTML =
      '<input id="search"><div id="reply" contenteditable="true"></div><button id="b"></button>';

    // when / then
    document.getElementById('search')?.focus();
    expect(isEditing(document)).toBe(true);
    document.getElementById('reply')?.focus();
    expect(isEditing(document)).toBe(true);
    document.getElementById('b')?.focus();
    expect(isEditing(document)).toBe(false);
  });

  it('that no focus should result into not editing', () => {
    // given
    document.body.innerHTML = '<p>text</p>';
    (document.activeElement as HTMLElement | null)?.blur();

    // then
    expect(isEditing(document)).toBe(false);
  });
});
