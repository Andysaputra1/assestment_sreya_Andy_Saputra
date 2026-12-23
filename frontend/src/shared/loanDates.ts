const date = new Intl.DateTimeFormat('id-ID', { day: 'numeric', month: 'short', year: 'numeric' })

export function formatDate(value: string) {
  return date.format(new Date(value.length === 10 ? value + 'T00:00:00' : value))
}

export function today() {
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Jakarta' }).format(new Date())
}
