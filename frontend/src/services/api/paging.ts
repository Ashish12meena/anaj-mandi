/** A page of a register, or every row that matches (an export; the server refuses more than 10,000). */
export type PageNo = number | 'all'

export const pageParams = (page: PageNo, size: number) =>
  new URLSearchParams(page === 'all' ? { export: 'true' } : { page: String(page), size: String(size) })

/** The same for the sample data, which is filtered in the browser. */
export const pageOf = <T>(rows: T[], page: PageNo, size: number) => (page === 'all' ? rows : rows.slice((page - 1) * size, page * size))
