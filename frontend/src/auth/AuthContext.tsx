import { createContext, useContext, useMemo, useState } from 'react'
import { api, session } from '../api'
import type { LoginResult, User } from '../types'

interface AuthValue { user: User | null; login: (email: string, password: string) => Promise<User>; logout: () => Promise<void> }
const AuthContext = createContext<AuthValue | null>(null)
export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(() => session.user())
  const value = useMemo<AuthValue>(() => ({
    user,
    login: async (email, password) => { const result: LoginResult = await api.login(email, password); session.save(result); setUser(result.user); return result.user },
    logout: async () => { await api.logout(); setUser(null) },
  }), [user])
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
export function useAuth() { const value = useContext(AuthContext); if (!value) throw new Error('useAuth must be used within AuthProvider'); return value }
