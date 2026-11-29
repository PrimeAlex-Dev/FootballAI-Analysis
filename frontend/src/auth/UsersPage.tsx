import { useEffect, useState } from 'react'
import { request, query, errorMessage, type Page } from '../shared/api'
import { useAuth, type User } from './Auth'
import { passwordRuleMessage, validNewPassword } from './passwordRule'
import './users.css'

type Role = User['role']
type Status = User['status']
const roles: Role[] = ['ADMIN', 'EXPERT', 'CUSTOMER']
const roleNames: Record<Role, string> = {
  ADMIN: 'Admin',
  EXPERT: 'Chuyên gia',
  CUSTOMER: 'Khách',
}

export default function UsersPage() {
  const { user: current } = useAuth()
  const [records, setRecords] = useState<Page<User> | null>(null)
  const [search, setSearch] = useState('')
  const [term, setTerm] = useState('')
  const [role, setRole] = useState<Role | ''>('')
  const [status, setStatus] = useState<Status | ''>('')
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(20)
  const [editing, setEditing] = useState<User | 'new' | null>(null)
  const [passwordTarget, setPasswordTarget] = useState<User | null>(null)
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [formRole, setFormRole] = useState<Role>('CUSTOMER')
  const [busy, setBusy] = useState(false)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [version, setVersion] = useState(0)
  useEffect(() => {
    let active = true
    setLoading(true)
    request<Page<User>>(
      `/admin/users?${query({ search: term, role, status, page, size })}`,
    )
      .then((data) => {
        if (active) {
          setRecords(data)
          setError('')
        }
      })
      .catch((issue) => {
        if (active) {
          setRecords(null)
          setError(errorMessage(issue))
        }
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [term, role, status, page, size, version])
  function open(item: User | 'new') {
    setEditing(item)
    setUsername(item === 'new' ? '' : item.username)
    setFormRole(item === 'new' ? 'CUSTOMER' : item.role)
    setPassword('')
    setError('')
  }
  async function save(event: React.FormEvent) {
    event.preventDefault()
    if (!editing) return
    if (editing === 'new' && !validNewPassword(password)) {
      setError(passwordRuleMessage)
      return
    }
    setBusy(true)
    setError('')
    setNotice('')
    try {
      if (editing === 'new') {
        await request('/admin/users', {
          method: 'POST',
          body: JSON.stringify({ username, password, role: formRole }),
        })
      } else {
        await request(`/admin/users/${editing.id}`, {
          method: 'PUT',
          body: JSON.stringify({ username, role: formRole }),
        })
      }
      setEditing(null)
      setNotice('Đã lưu tài khoản.')
      setVersion((value) => value + 1)
    } catch (issue) {
      setError(errorMessage(issue))
    } finally {
      setBusy(false)
    }
  }
  async function action(item: User, kind: 'status' | 'delete') {
    const text =
      kind === 'delete'
        ? `Xóa tài khoản ${item.username}?`
        : `${item.status === 'ACTIVE' ? 'Chặn' : 'Mở chặn'} ${item.username}?`
    if (!window.confirm(text)) return
    setBusy(true)
    setError('')
    setNotice('')
    try {
      if (kind === 'delete')
        await request(`/admin/users/${item.id}`, { method: 'DELETE' })
      if (kind === 'status')
        await request(`/admin/users/${item.id}/status`, {
          method: 'PATCH',
          body: JSON.stringify({
            status: item.status === 'ACTIVE' ? 'BLOCKED' : 'ACTIVE',
          }),
        })
      setNotice('Thao tác thành công.')
      setVersion((value) => value + 1)
    } catch (issue) {
      setError(errorMessage(issue))
    } finally {
      setBusy(false)
    }
  }
  async function resetPassword(event: React.FormEvent) {
    event.preventDefault()
    if (!passwordTarget) return
    if (!validNewPassword(password)) {
      setError(passwordRuleMessage)
      return
    }
    setBusy(true)
    setError('')
    try {
      await request(`/admin/users/${passwordTarget.id}/password`, {
        method: 'PUT',
        body: JSON.stringify({ password }),
      })
      setPasswordTarget(null)
      setPassword('')
      setNotice('Đã đặt lại mật khẩu.')
    } catch (issue) {
      setError(errorMessage(issue))
    } finally {
      setBusy(false)
    }
  }
  return (
    <>
      <div className="page-heading">
        <div>
          <span className="eyebrow">FOOTBALL DATA / MANAGEMENT</span>
          <h1>
            Người dùng<span className="heading-dot">.</span>
          </h1>
          <p>Quản lý tài khoản và quyền truy cập.</p>
        </div>
        <button className="primary-button" onClick={() => open('new')}>
          + Thêm người dùng
        </button>
      </div>
      <section className="ui-card" style={{ padding: 24 }}>
        <form
          onSubmit={(event) => {
            event.preventDefault()
            setPage(0)
            setTerm(search)
          }}
          className="users-filters"
        >
          <label>
            Tên đăng nhập
            <input
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Tìm tên đăng nhập"
            />
          </label>
          <label>
            Quyền
            <select
              value={role}
              onChange={(event) => {
                setRole(event.target.value as Role | '')
                setPage(0)
              }}
            >
              <option value="">Tất cả</option>
              {roles.map((value) => (
                <option key={value} value={value}>
                  {roleNames[value]}
                </option>
              ))}
            </select>
          </label>
          <label>
            Trạng thái
            <select
              value={status}
              onChange={(event) => {
                setStatus(event.target.value as Status | '')
                setPage(0)
              }}
            >
              <option value="">Tất cả</option>
              <option value="ACTIVE">Hoạt động</option>
              <option value="BLOCKED">Đã chặn</option>
            </select>
          </label>
          <button type="submit">Tìm kiếm</button>
          <button
            type="button"
            onClick={() => {
              setSearch('')
              setTerm('')
              setRole('')
              setStatus('')
              setPage(0)
            }}
          >
            Đặt lại
          </button>
        </form>
        {notice && <p role="status">{notice}</p>}
        {error && (
          <p role="alert" className="auth-error">
            {error}
          </p>
        )}
        {loading ? (
          <p>Đang tải...</p>
        ) : records?.content.length ? (
          <div className="users-table-wrap">
            <table className="users-table">
              <thead>
                <tr>
                  <th>Tên đăng nhập</th>
                  <th>Quyền</th>
                  <th>Trạng thái</th>
                  <th>Ngày tạo</th>
                  <th>Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {records.content.map((item) => (
                  <tr key={item.id}>
                    <td>{item.username}</td>
                    <td>{roleNames[item.role]}</td>
                    <td>
                      {item.status === 'ACTIVE' ? 'Hoạt động' : 'Đã chặn'}
                    </td>
                    <td>
                      {new Date(item.createdAt ?? '').toLocaleDateString(
                        'vi-VN',
                      )}
                    </td>
                    <td className="users-actions">
                      <button onClick={() => open(item)}>Sửa</button>
                      <button
                        onClick={() => {
                          setPasswordTarget(item)
                          setPassword('')
                          setError('')
                        }}
                        disabled={busy}
                      >
                        Đặt mật khẩu
                      </button>
                      <button
                        onClick={() => action(item, 'status')}
                        disabled={busy || item.id === current?.id}
                      >
                        {item.status === 'ACTIVE' ? 'Chặn' : 'Mở chặn'}
                      </button>
                      <button
                        onClick={() => action(item, 'delete')}
                        disabled={busy || item.id === current?.id}
                      >
                        Xóa
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <p>Chưa có người dùng phù hợp.</p>
        )}
        {records && (
          <div className="users-pagination">
            <span>
              {records.page.totalElements} tài khoản · Trang {page + 1}/
              {Math.max(1, records.page.totalPages)}
            </span>
            <label>
              Số dòng{' '}
              <select
                value={size}
                onChange={(event) => {
                  setSize(Number(event.target.value))
                  setPage(0)
                }}
              >
                <option>10</option>
                <option>20</option>
                <option>50</option>
              </select>
            </label>
            <button
              disabled={page === 0}
              onClick={() => setPage((value) => value - 1)}
            >
              Trước
            </button>
            <button
              disabled={page + 1 >= records.page.totalPages}
              onClick={() => setPage((value) => value + 1)}
            >
              Sau
            </button>
          </div>
        )}
      </section>
      {editing && (
        <div
          className="users-overlay"
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setEditing(null)
          }}
        >
          <form
            className="users-dialog"
            onSubmit={save}
            role="dialog"
            aria-modal="true"
            aria-label={
              editing === 'new' ? 'Thêm người dùng' : 'Sửa người dùng'
            }
          >
            <h2>{editing === 'new' ? 'Thêm người dùng' : 'Sửa người dùng'}</h2>
            <label>
              Tên đăng nhập
              <input
                value={username}
                onChange={(event) => setUsername(event.target.value)}
                minLength={3}
                maxLength={100}
                required
              />
            </label>
            {editing === 'new' && (
              <>
                <label>
                  Mật khẩu
                  <input
                    type="password"
                    value={password}
                    onChange={(event) => setPassword(event.target.value)}
                    minLength={6}
                    maxLength={12}
                    required
                    autoComplete="new-password"
                  />
                </label>
                <p>{passwordRuleMessage}</p>
              </>
            )}
            <label>
              Quyền
              <select
                value={formRole}
                onChange={(event) => setFormRole(event.target.value as Role)}
              >
                {roles.map((value) => (
                  <option key={value} value={value}>
                    {roleNames[value]}
                  </option>
                ))}
              </select>
            </label>
            {error && (
              <p role="alert" className="auth-error">
                {error}
              </p>
            )}
            <div className="users-actions">
              <button type="button" onClick={() => setEditing(null)}>
                Hủy
              </button>
              <button disabled={busy} type="submit">
                {busy ? 'Đang lưu...' : 'Lưu'}
              </button>
            </div>
          </form>
        </div>
      )}
      {passwordTarget && (
        <div
          className="users-overlay"
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setPasswordTarget(null)
          }}
        >
          <form
            className="users-dialog"
            role="dialog"
            aria-modal="true"
            aria-label="Đặt lại mật khẩu"
            onSubmit={resetPassword}
          >
            <h2>Đặt lại mật khẩu</h2>
            <p>{passwordTarget.username}</p>
            <label>
              Mật khẩu mới
              <input
                type="password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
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
            <div className="users-actions">
              <button type="button" onClick={() => setPasswordTarget(null)}>
                Hủy
              </button>
              <button type="submit" disabled={busy}>
                {busy ? 'Đang lưu...' : 'Lưu'}
              </button>
            </div>
          </form>
        </div>
      )}
    </>
  )
}
