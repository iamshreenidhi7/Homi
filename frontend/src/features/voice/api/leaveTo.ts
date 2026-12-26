/** Sends the browser to another site, e.g. back to Amazon with the authorization code. */
export function leaveTo(url: string): void {
  window.location.assign(url);
}
