// Access tokens shaped like the ones of the api (header.payload.signature). The signature is not checked by the app.

const base64Url = (json: object) => btoa(JSON.stringify(json)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')

export const staffToken = (role: string) => `${base64Url({ alg: 'HS256' })}.${base64Url({ typ: 'STAFF', role })}.signature`
