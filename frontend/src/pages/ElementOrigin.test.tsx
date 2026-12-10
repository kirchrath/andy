import { render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it } from 'vitest';

import { initI18n } from '../i18n';
import { ElementOrigin } from './ElementOrigin';

describe('ElementOrigin', () => {
  beforeEach(async () => {
    await initI18n();
  });

  it('that an email origin should result into its sender and subject', () => {
    // when
    render(<ElementOrigin source="MAIL" origin={{ from: 'Power company', subject: 'Invoice' }} />);

    // then
    expect(screen.getByText('Aus einer E-Mail erkannt')).toBeInTheDocument();
    expect(screen.getByText('Von: Power company')).toBeInTheDocument();
    expect(screen.getByText('Betreff: Invoice')).toBeInTheDocument();
  });

  it('that a source without email should result into its text only', () => {
    // when
    render(<ElementOrigin source="CONTRACT" origin={undefined} />);

    // then
    expect(screen.getByText('Aus einem Vertrag erstellt')).toBeInTheDocument();
    expect(screen.queryByText(/Von:/)).not.toBeInTheDocument();
  });
});
