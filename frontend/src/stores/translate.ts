import i18n from 'i18next';

/** Translates a text of the user interface; stores that show texts outside of components get it from outside. */
export type Translate = (key: string, options?: Record<string, unknown>) => string;

/** The translation of the user interface in the language chosen at the moment. */
export const translate: Translate = (key, options) => (i18n.t as unknown as Translate)(key, options);
