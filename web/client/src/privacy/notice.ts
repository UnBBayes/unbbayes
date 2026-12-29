// The addresses of the privacy notice (issue #3830) and the terms of use (#3863), as the editor links them. An operator's own
// page is a whole address and stays as it is. The public copy's are pages of this server, /privacy and /terms, which are in
// the editor's two languages.

/** Whether it is a page of this server, which only the public copy has. */
export const isOwn = (notice: string) => notice.startsWith('/');

/** The server's own page in the editor's language; the browser may ask for another one than the editor shows. */
export function noticeAddress(notice: string, locale: string): string {
  return isOwn(notice) ? `${notice}?lang=${encodeURIComponent(locale)}` : notice;
}

/** What it says about guests. Another operator's notice has no section that we know of, so it opens at its start. */
export function guestSection(notice: string): string {
  return isOwn(notice) ? `${notice}#guests` : notice;
}
