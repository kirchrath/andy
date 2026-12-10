/** Leaves the app for another address, e.g. the consent page of a provider. */
export type Redirect = (url: string) => void;

export const redirectTo: Redirect = (url) => {
  window.location.assign(url);
};
