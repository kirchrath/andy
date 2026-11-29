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
    render(<ElementOrigin origin={{ source: 'MAIL', from: 'Power company', subject: 'Invoice' }} />);

    // then
    expect(screen.getByText('Aus einer E-Mail erkannt')).toBeInTheDocument();
    expect(screen.getByText('Von: Power company')).toBeInTheDocument();
    expect(screen.getByText('Betreff: Invoice')).toBeInTheDocument();
  });

  it('that a kafka origin should result into its cluster and topic', () => {
    // when
    render(<ElementOrigin origin={{ source: 'KAFKA', from: 'partner', subject: 'orders_dlt' }} />);

    // then
    expect(screen.getByText('Aus einem Kafka-Topic angelegt')).toBeInTheDocument();
    expect(screen.getByText('Cluster: partner')).toBeInTheDocument();
    expect(screen.getByText('Topic: orders_dlt')).toBeInTheDocument();
  });

  it('that no origin should result into the text for elements from before', () => {
    // when
    render(<ElementOrigin origin={undefined} />);

    // then
    expect(screen.getByText('Von Andy aus einer Eingabe erkannt')).toBeInTheDocument();
  });
});
