import { makeAutoObservable, reaction } from 'mobx';

import type {
  AndyAppointmentClient,
  AndyAppointmentPushConnector,
  AppointmentListItemDto,
  PushConnection,
} from '../api';
import type { Notifier } from '../services';
import type { LifeAreaStore } from './LifeAreaStore';
import type { NotificationSettingsStore } from './NotificationSettingsStore';
import type { Translate } from './translate';

const RANGE_PATH = '/appointments/range';
const MINUTE_MS = 60_000;
/** An appointment is announced this long before it begins. */
export const REMINDER_MINUTES = 5;
/** The appointments of this period are known; later ones are loaded when they come near. */
const LOOKAHEAD_MS = 24 * 60 * MINUTE_MS;
export const CHECK_SECONDS = 30;
export const REFRESH_MINUTES = 5;

/**
 * Shows a notification of the operating system shortly before an appointment with a time begins, as long as Andy is
 * open in a browser. It keeps the appointments of the next day (updated by push signals and every few minutes) and
 * checks them every half minute. Each appointment is announced once for its beginning; whether anything is shown is up
 * to the common notification switch.
 */
export class AppointmentReminderStore {
  private readonly client: AndyAppointmentClient;
  private readonly connectPush: AndyAppointmentPushConnector;
  private readonly lifeAreaStore: LifeAreaStore;
  private readonly notifier: Notifier;
  private readonly settings: NotificationSettingsStore;
  private readonly translate: Translate;
  private readonly now: () => Date;
  private upcoming: AppointmentListItemDto[] = [];
  private readonly announced = new Set<string>();
  private pushConnection: PushConnection | null = null;
  private onOpen: ((id: string) => void) | null = null;
  private checkTimer: ReturnType<typeof setInterval> | null = null;
  private refreshTimer: ReturnType<typeof setInterval> | null = null;
  private stopReaction: (() => void) | null = null;

  constructor(
    client: AndyAppointmentClient,
    connectPush: AndyAppointmentPushConnector,
    lifeAreaStore: LifeAreaStore,
    notifier: Notifier,
    settings: NotificationSettingsStore,
    translate: Translate,
    now: () => Date = () => new Date(),
  ) {
    this.client = client;
    this.connectPush = connectPush;
    this.lifeAreaStore = lifeAreaStore;
    this.notifier = notifier;
    this.settings = settings;
    this.translate = translate;
    this.now = now;
    makeAutoObservable(this, {
      client: false,
      connectPush: false,
      lifeAreaStore: false,
      notifier: false,
      settings: false,
      translate: false,
      now: false,
      stopReaction: false,
    } as never);
  }

  /**
   * Watches the appointments as long as the notifications are switched on; {@code onOpen} is called with the id of the
   * appointment when its notification is clicked.
   */
  start(onOpen: (id: string) => void): void {
    this.onOpen = onOpen;
    this.stopReaction ??= reaction(
      () => this.settings.active,
      (active) => {
        if (active) {
          this.watch();
        } else {
          void this.unwatch();
        }
      },
      { fireImmediately: true },
    );
  }

  async stop(): Promise<void> {
    this.stopReaction?.();
    this.stopReaction = null;
    await this.unwatch();
  }

  private watch(): void {
    this.pushConnection ??= this.connectPush({
      onSignal: () => void this.refresh(),
      onConnected: () => void this.refresh(),
      onDisconnected: () => undefined,
    });
    this.checkTimer ??= setInterval(() => {
      this.check();
    }, CHECK_SECONDS * 1000);
    this.refreshTimer ??= setInterval(() => void this.refresh(), REFRESH_MINUTES * MINUTE_MS);
    void this.refresh();
  }

  private async unwatch(): Promise<void> {
    if (this.checkTimer !== null) {
      clearInterval(this.checkTimer);
    }
    if (this.refreshTimer !== null) {
      clearInterval(this.refreshTimer);
    }
    this.checkTimer = null;
    this.refreshTimer = null;
    const connection = this.pushConnection;
    this.pushConnection = null;
    await connection?.close();
  }

  /** Loads the appointments of the next day; a failure keeps the known ones. */
  async refresh(): Promise<void> {
    const from = this.now();
    const to = new Date(from.getTime() + LOOKAHEAD_MS);
    try {
      const { data } = await this.client.GET(RANGE_PATH, {
        params: { query: { from: from.toISOString(), to: to.toISOString() } },
      });
      if (data !== undefined) {
        this.upcoming = data.items;
        this.check();
      }
    } catch {
      // The next refresh tries again; reminders are only a hint.
    }
  }

  /** Announces the appointments that begin within the reminder time and were not announced for this beginning yet. */
  check(): void {
    const now = this.now().getTime();
    for (const appointment of this.upcoming) {
      const start = Date.parse(appointment.start);
      const key = `${appointment.id}|${appointment.start}`;
      if (
        appointment.allDay ||
        appointment.status !== 'SCHEDULED' ||
        start <= now ||
        start - now > REMINDER_MINUTES * MINUTE_MS ||
        this.announced.has(key) ||
        !this.lifeAreaStore.isVisible(appointment.area)
      ) {
        continue;
      }
      this.announced.add(key);
      this.announce(appointment, Math.ceil((start - now) / MINUTE_MS));
    }
  }

  private announce(appointment: AppointmentListItemDto, minutes: number): void {
    const time = new Date(appointment.start).toLocaleTimeString(undefined, { hour: '2-digit', minute: '2-digit' });
    const body = appointment.location === undefined ? time : `${time} · ${appointment.location}`;
    const { id } = appointment;
    this.notifier.show(
      { title: this.translate('notifications.appointmentTitle', { title: appointment.title, minutes }), body, tag: id },
      () => {
        this.onOpen?.(id);
      },
    );
  }
}
