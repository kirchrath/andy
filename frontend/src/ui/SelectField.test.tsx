import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import { SelectField } from './SelectField';

const OPTIONS = [
  { value: 'a', label: 'Alpha' },
  { value: 'b', label: 'Beta' },
];

describe('SelectField', () => {
  it('that choosing an option should result into a change with its value', async () => {
    // given
    const onChange = vi.fn();
    render(<SelectField label="Choice" options={OPTIONS} value="a" onChange={onChange} />);

    // when
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Choice' }), 'Beta');

    // then
    expect(onChange).toHaveBeenCalledWith('b');
  });

  it('that the given value should result into the selected option and the class into the wrapper', () => {
    // when
    render(<SelectField label="Choice" options={OPTIONS} value="b" onChange={vi.fn()} className="tenant-switch" />);

    // then
    expect(screen.getByRole('combobox', { name: 'Choice' })).toHaveValue('b');
    expect(screen.getByRole('combobox').parentElement).toHaveClass('tenant-switch');
  });
});
