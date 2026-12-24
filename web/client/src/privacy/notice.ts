// The address of the privacy notice, as the editor links it (issue #3830). An operator's own notice is a whole address and
// stays as it is. The public copy's is a page of this server, /privacy, which is in the editor's two languages.

const isOwn = (notice: string) => notice.startsWith('/');

/** The server's own page in the editor's language; the browser may ask for another one than the editor shows. */
export function noticeAddress(notice: string, locale: string): string {
  return isOwn(notice) ? `${notice}?lang=${encodeURIComponent(locale)}` : notice;
}

/** What it says about guests. Another operator's notice has no section that we know of, so it opens at its start. */
export function guestSection(notice: string): string {
  return isOwn(notice) ? `${notice}#guests` : notice;
}
