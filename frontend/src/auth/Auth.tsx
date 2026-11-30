import { createContext, useContext, useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { Eye, EyeOff } from 'lucide-react'
import {
  Link,
  Navigate,
  Outlet,
  useLocation,
  useNavigate,
} from 'react-router-dom'
import { ApiError, request, errorMessage } from '../shared/api'
import { passwordRuleMessage, validNewPassword } from './passwordRule'
import './auth.css'

export type User = {
  id: number
  username: string
  role: 'ADMIN' | 'EXPERT' | 'CUSTOMER'
  status: 'ACTIVE' | 'BLOCKED'
  createdAt: string
  updatedAt: string
}
type AuthState = {
  user: User | null
  loading: boolean
  login: (username: string, password: string) => Promise<User>
  logout: () => Promise<void>
}
const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [loading, setLoading] = useState(true)
  useEffect(() => {
    const expired = () => setUser(null)
    window.addEventListener('football-auth-expired', expired)
    return () => window.removeEventListener('football-auth-expired', expired)
  }, [])
  useEffect(() => {
    let active = true
    const expiresAt = sessionStorage.getItem('football-auth-expires-at')
    if (
      !sessionStorage.getItem('football-auth-token') ||
      (expiresAt && Date.parse(expiresAt) <= Date.now())
    ) {
      sessionStorage.removeItem('football-auth-token')
      sessionStorage.removeItem('football-auth-expires-at')
      setLoading(false)
      return
    }
    request<User>('/auth/me')
      .then((value) => {
        if (active) setUser(value)
      })
      .catch(() => {
        if (active) {
          sessionStorage.removeItem('football-auth-token')
          sessionStorage.removeItem('football-auth-expires-at')
        }
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [])
  useEffect(() => {
    if (!user) return
    const expiresAt = sessionStorage.getItem('football-auth-expires-at')
    if (!expiresAt) return
    const remaining = Date.parse(expiresAt) - Date.now()
    if (remaining <= 0) {
      sessionStorage.removeItem('football-auth-token')
      sessionStorage.removeItem('football-auth-expires-at')
      setUser(null)
      return
    }
    const timer = window.setTimeout(() => {
      sessionStorage.removeItem('football-auth-token')
      sessionStorage.removeItem('football-auth-expires-at')
      setUser(null)
    }, remaining)
    return () => window.clearTimeout(timer)
  }, [user])
  async function login(username: string, password: string) {
    const result = await request<{ accessToken: string; expiresAt: string }>(
      '/auth/login',
      {
        method: 'POST',
        body: JSON.stringify({ username, password }),
      },
    )
    sessionStorage.setItem('football-auth-token', result.accessToken)
    sessionStorage.setItem('football-auth-expires-at', result.expiresAt)
    try {
      const current = await request<User>('/auth/me')
      setUser(current)
      return current
    } catch (error) {
      sessionStorage.removeItem('football-auth-token')
      sessionStorage.removeItem('football-auth-expires-at')
      throw error
    }
  }
  async function logout() {
    try {
      await request<void>('/auth/logout', { method: 'POST' })
    } finally {
      sessionStorage.removeItem('football-auth-token')
      sessionStorage.removeItem('football-auth-expires-at')
      setUser(null)
    }
  }
  return (
    <AuthContext.Provider value={{ user, loading, login, logout }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  const value = useContext(AuthContext)
  if (!value) throw new Error('AuthProvider is missing')
  return value
}

export function RequireAuth({ admin = false }: { admin?: boolean }) {
  const { user, loading } = useAuth()
  const location = useLocation()
  if (loading)
    return <main className="auth-page">Đang kiểm tra đăng nhập...</main>
  if (!user)
    return (
      <Navigate
        to="/login"
        replace
        state={{ from: location.pathname + location.search }}
      />
    )
  if (admin && user.role !== 'ADMIN') return <Navigate to="/matches" replace />
  return <Outlet />
}

export function AuthPage({ register = false }: { register?: boolean }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [rateLimited, setRateLimited] = useState(false)
  const { user, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  if (user)
    return (
      <Navigate
        to={user.role === 'ADMIN' ? '/dashboard' : '/matches'}
        replace
      />
    )
  async function submit(event: React.FormEvent) {
    event.preventDefault()
    if (register && !validNewPassword(password)) {
      setError(passwordRuleMessage)
      return
    }
    setBusy(true)
    setError('')
    try {
      if (register) {
        await request('/auth/register', {
          method: 'POST',
          body: JSON.stringify({ username, password }),
        })
        navigate('/login', { replace: true, state: { registered: true } })
      } else {
        const current = await login(username, password)
        const from = location.state?.from
        navigate(
          typeof from === 'string' &&
            from.startsWith('/') &&
            !from.startsWith('//')
            ? from
            : current.role === 'ADMIN'
              ? '/dashboard'
              : '/matches',
          { replace: true },
        )
      }
    } catch (issue) {
      if (register && issue instanceof ApiError && issue.status === 429) {
        setRateLimited(true)
      } else {
        setError(errorMessage(issue))
      }
    } finally {
      setBusy(false)
    }
  }
  return (
    <main className="auth-page">
      <form className="auth-card" onSubmit={submit}>
        <span className="auth-eyebrow">
          <img src="/brand-mark.svg" alt="" width="30" height="30" />
          OddAI
        </span>
        <h1>{register ? 'Đăng ký' : 'Đăng nhập'}</h1>
        {!register && location.state?.registered && (
          <p>Tạo tài khoản thành công. Hãy đăng nhập.</p>
        )}
        <label>
          Tên đăng nhập
          <input
            value={username}
            onChange={(event) => setUsername(event.target.value)}
            required
            minLength={3}
            maxLength={100}
            autoComplete="username"
          />
        </label>
        <label>
          Mật khẩu
          <span className="auth-password-field">
            <input
              type={showPassword ? 'text' : 'password'}
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
              minLength={register ? 6 : undefined}
              maxLength={register ? 12 : undefined}
              autoComplete={register ? 'new-password' : 'current-password'}
            />
            <button
              className="auth-password-toggle"
              type="button"
              aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
              aria-pressed={showPassword}
              onClick={() => setShowPassword((current) => !current)}
            >
              {showPassword ? <EyeOff size={20} /> : <Eye size={20} />}
            </button>
          </span>
        </label>
        {register && <p>{passwordRuleMessage}</p>}
        {error && (
          <p role="alert" className="auth-error">
            {error}
          </p>
        )}
        <button type="submit" disabled={busy}>
          {busy ? 'Đang xử lý...' : register ? 'Tạo tài khoản' : 'Đăng nhập'}
        </button>
        <p>
          {register ? (
            <Link to="/login">Đã có tài khoản? Đăng nhập</Link>
          ) : (
            <Link to="/register">Tạo tài khoản mới</Link>
          )}
        </p>
        <a
          className="auth-support"
          href="https://www.facebook.com/profile.php?id=61567658972848"
          target="_blank"
          rel="noopener noreferrer"
        >
          Liên hệ Admin hỗ trợ
        </a>
      </form>
      {rateLimited && (
        <div className="auth-dialog-backdrop">
          <div
            className="auth-dialog"
            role="alertdialog"
            aria-modal="true"
            aria-labelledby="registration-limit-title"
            aria-describedby="registration-limit-message"
          >
            <h2 id="registration-limit-title">Tạm giới hạn đăng ký</h2>
            <p id="registration-limit-message">
              Bạn đã bị giới hạn do yêu cầu quá nhiều, vui lòng thử lại sau.
            </p>
            <button type="button" onClick={() => setRateLimited(false)}>
              Đã hiểu
            </button>
          </div>
        </div>
      )}
    </main>
  )
}

export function AccountPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  async function submit(event: React.FormEvent) {
    event.preventDefault()
    if (!validNewPassword(newPassword)) {
      setError(passwordRuleMessage)
      return
    }
    setBusy(true)
    setError('')
    try {
      await request<void>('/auth/password', {
        method: 'PUT',
        body: JSON.stringify({ currentPassword, newPassword }),
      })
      sessionStorage.removeItem('football-auth-token')
      sessionStorage.removeItem('football-auth-expires-at')
      window.dispatchEvent(new Event('football-auth-expired'))
      navigate('/login', { replace: true, state: { passwordChanged: true } })
    } catch (issue) {
      setError(errorMessage(issue))
    } finally {
      setBusy(false)
    }
  }
  return (
    <main className="auth-page">
      <form className="auth-card" onSubmit={submit}>
        <span className="auth-eyebrow">
          <img src="/brand-mark.svg" alt="" width="30" height="30" />
          OddAI
        </span>
        <h1>Tài khoản</h1>
        <p>{user?.username}</p>
        <label>
          Mật khẩu hiện tại
          <input
            type="password"
            value={currentPassword}
            onChange={(event) => setCurrentPassword(event.target.value)}
            autoComplete="current-password"
            required
          />
        </label>
        <label>
          Mật khẩu mới
          <input
            type="password"
            value={newPassword}
            onChange={(event) => setNewPassword(event.target.value)}
            minLength={6}
            maxLength={12}
            autoComplete="new-password"
            required
          />
        </label>
        <p>{passwordRuleMessage}</p>
        {error && (
          <p role="alert" className="auth-error">
            {error}
          </p>
        )}
        <button disabled={busy} type="submit">
          Đổi mật khẩu
        </button>
        <Link to={user?.role === 'ADMIN' ? '/dashboard' : '/matches'}>
          Quay lại
        </Link>
      </form>
    </main>
  )
}
