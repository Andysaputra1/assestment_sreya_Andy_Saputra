export type LoginRequest = {
  username: string
  password: string
}

export type LoginResponse = {
  token: string
}

export type CurrentUser = {
  id: number
  username: string
  role: 'admin' | 'user'
}
