import { ArrowLeft, House } from 'lucide-react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/Auth'
import './not-found.css'

export default function NotFoundPage() {
  const { user, loading } = useAuth()
  const navigate = useNavigate()

  if (loading) {
    return <main className="not-found not-found-loading">Đang tải...</main>
  }

  const home =
    user?.role === 'ADMIN' ? '/dashboard' : user ? '/matches' : '/login'
  const homeLabel =
    user?.role === 'ADMIN' ? 'Về dashboard' : user ? 'Về trận đấu' : 'Đăng nhập'
  const themeKey =
    user?.role === 'ADMIN' ? 'football-ui-theme' : 'football-customer-theme'
  let storedTheme: string | null = null
  try {
    storedTheme = localStorage.getItem(themeKey)
  } catch {
    // Theme storage is optional.
  }
  const dark = user
    ? storedTheme === 'dark' ||
      (user.role !== 'ADMIN' && storedTheme !== 'light')
    : undefined

  function goBack() {
    if (window.history.state?.idx > 0) {
      navigate(-1)
    } else {
      navigate(home, { replace: true })
    }
  }

  return (
    <main
      className="not-found"
      data-theme={dark === undefined ? undefined : dark ? 'dark' : 'light'}
    >
      <div className="not-found-shell">
        <Link className="not-found-brand" to={home}>
          <span className="not-found-brand-mark">
            <img src="/brand-mark.svg" alt="" width="38" height="38" />
          </span>
          Odd<strong>AI</strong>
        </Link>
        <section className="not-found-card" aria-labelledby="not-found-title">
          <span className="not-found-kicker">404 / KHÔNG TÌM THẤY</span>
          <div className="not-found-number" aria-hidden="true">
            404<span>.</span>
          </div>
          <h1 id="not-found-title">Không tìm thấy trang</h1>
          <p>Đường dẫn này không tồn tại hoặc đã được thay đổi.</p>
          <div className="not-found-actions">
            <button
              type="button"
              onClick={goBack}
              className="not-found-secondary"
            >
              <ArrowLeft size={18} /> Quay lại
            </button>
            <Link to={home} className="not-found-primary">
              <House size={18} /> {homeLabel}
            </Link>
          </div>
        </section>
      </div>
    </main>
  )
}
