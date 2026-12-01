/** Lower case without diacritics, so «inaq» finds «Iñaquito» (same rule as the api search). */
export function normalizeName(text: string): string {
  return text
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim();
}

/** The items whose name contains `query`, ignoring case and diacritics. */
export function filterByName<T extends { readonly name: string }>(
  items: readonly T[],
  query: string,
): readonly T[] {
  const wanted = normalizeName(query);
  return wanted === '' ? items : items.filter((item) => normalizeName(item.name).includes(wanted));
}
