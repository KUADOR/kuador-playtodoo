/** Preview of a file that is not uploaded yet. */
export interface PreviewUrls {
  create(file: File): string
  revoke(url: string): void
}

/** The browser shows a local file through an object URL, which must be revoked when it is no longer shown. */
export const browserPreviewUrls: PreviewUrls = {
  create: (file) => URL.createObjectURL(file),
  revoke: (url) => URL.revokeObjectURL(url),
}
