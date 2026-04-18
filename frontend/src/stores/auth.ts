import { defineStore } from 'pinia'

export interface UserProfile {
  id: number
  username: string
  realName: string
  role: 'STUDENT' | 'ADMIN'
  studentNo?: string | null
  phone?: string | null
  email?: string | null
  status: number
}

interface AuthState {
  token: string
  user: UserProfile | null
}

const TOKEN_KEY = 'campus-badminton-token'
const USER_KEY = 'campus-badminton-user'

export const useAuthStore = defineStore('auth', {
  state: (): AuthState => ({
    token: '',
    user: null,
  }),
  actions: {
    setAuth(token: string, user: UserProfile) {
      this.token = token
      this.user = user
      localStorage.setItem(TOKEN_KEY, token)
      localStorage.setItem(USER_KEY, JSON.stringify(user))
    },
    restore() {
      if (this.token) {
        return
      }
      const token = localStorage.getItem(TOKEN_KEY)
      const user = localStorage.getItem(USER_KEY)
      this.token = token ?? ''
      this.user = user ? (JSON.parse(user) as UserProfile) : null
    },
    clear() {
      this.token = ''
      this.user = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    },
  },
})
