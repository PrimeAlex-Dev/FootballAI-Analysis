import { useState } from 'react'
import {
  ArrowUpRight,
  CalendarDays,
  Layers,
  LayoutDashboard,
  Moon,
  Sun,
  Trophy,
  Users,
  CalendarClock,
} from 'lucide-react'
import { Link, NavLink, Outlet } from 'react-router-dom'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/Auth'
import '../template-ui/template-ui.css'
import './dashboard.css'
const entries = [
  {
    path: '/dashboard/matches',
    label: 'Trận đấu',
    description: 'Quản lý lịch thi đấu và kết quả trận đấu.',
    icon: CalendarClock,
  },
  {
    path: '/dashboard/standings',
    label: 'Bảng xếp hạng',
    description: 'Import và quản lý bảng xếp hạng theo giải và mùa.',
    icon: Trophy,
  },
  {
    path: '/dashboard/teams',
    label: 'Đội bóng',
    description: 'Quản lý câu lạc bộ và đội tuyển quốc gia.',
    icon: Users,
  },
  {
    path: '/dashboard/competitions',
    label: 'Giải đấu',
    description: 'Quản lý thông tin và loại hình giải đấu.',
    icon: Trophy,
  },
  {
    path: '/dashboard/seasons',
    label: 'Mùa giải',
    description: 'Quản lý danh mục mùa giải dùng chung.',
    icon: CalendarDays,
  },
  {
    path: '/dashboard/users',
    label: 'Người dùng',
    description: 'Quản lý tài khoản và quyền truy cập.',
    icon: Users,
  },
  {
    path: '/dashboard/competition-seasons',
    label: 'Giải đấu theo mùa',
    description: 'Kết nối giải đấu với các mùa giải.',
    icon: Layers,
  },
]
export default function DashboardLayout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [dark, setDark] = useState(() => {
    try {
      return localStorage.getItem('football-ui-theme') === 'dark'
    } catch {
      return false
    }
  })
  return (
    <div className="ui-template admin" data-theme={dark ? 'dark' : 'light'}>
      <aside className="sidebar">
        <Link to="/dashboard" className="brand">
          <span className="brand-mark">
            <img src="/brand-mark.svg" alt="" width="34" height="34" />
          </span>
          OddAI
        </Link>
        <span className="sidebar-caption">QUẢN LÝ DỮ LIỆU</span>
        <nav aria-label="Điều hướng quản trị">
          <NavLink to="/dashboard" end>
            <LayoutDashboard size={19} />
            Tổng quan
          </NavLink>
          {entries.map(({ path, label, icon: Icon }) => (
            <NavLink to={path} key={path}>
              <Icon size={19} />
              {label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="workspace-note">
            <Layers size={22} />
            <strong>Nền tảng dữ liệu OddAI</strong>
            <p>
              Dữ liệu có cấu trúc.
              <br />
              Kết nối và tái sử dụng.
            </p>
            <Link to="/template-ui">Xem mẫu thiết kế ↗</Link>
          </div>
        </div>
      </aside>
      <main>
        <header className="topbar">
          <span className="breadcrumb">
            OddAI <span>/</span>
            <strong>Quản trị dữ liệu</strong>
          </span>
          <div className="topbar-actions">
            <span>{user?.username}</span>
            <Link to="/account">Tài khoản</Link>
            <button
              className="icon-button"
              onClick={async () => {
                await logout()
                navigate('/login')
              }}
            >
              Đăng xuất
            </button>
            <span className="preview-label">Không gian dữ liệu OddAI</span>
            <button
              className="icon-button"
              aria-label={
                dark
                  ? 'Chuyển sang giao diện sáng'
                  : 'Chuyển sang giao diện tối'
              }
              onClick={() =>
                setDark((value) => {
                  try {
                    localStorage.setItem(
                      'football-ui-theme',
                      value ? 'light' : 'dark',
                    )
                  } catch {
                    /* Storage is optional. */
                  }
                  return !value
                })
              }
            >
              {dark ? <Sun size={19} /> : <Moon size={19} />}
            </button>
          </div>
        </header>
        <div className="page-content">
          <Outlet />
        </div>
      </main>
    </div>
  )
}
export function DashboardHome() {
  return (
    <>
      <div className="page-heading">
        <div>
          <span className="eyebrow">ODDAI / DATA WORKSPACE</span>
          <h1>
            Không gian quản trị<span className="heading-dot">.</span>
          </h1>
          <p>Quản lý danh mục bóng đá trên cùng một nền tảng.</p>
        </div>
      </div>
      <section className="dashboard-intro">
        <span className="eyebrow">COLLECT ONCE. REUSE EVERYWHERE.</span>
        <h2>
          Nền tảng dữ liệu bắt đầu
          <br />
          từ những kết nối đúng.
        </h2>
        <p>
          Giải đấu và mùa giải là các danh mục độc lập.
          <br />
          Liên kết chúng để tổ chức từng giải đấu theo mùa.
        </p>
      </section>
      <div className="management-links">
        {entries.map(({ path, label, description, icon: Icon }, index) => (
          <Link className="ui-card management-link" key={path} to={path}>
            <span className="metric-icon">
              <Icon size={23} />
            </span>
            <span className="eyebrow">0{index + 1} / DANH MỤC</span>
            <h2>{label}</h2>
            <p>{description}</p>
            <span className="text-link">
              Mở quản lý <ArrowUpRight size={17} />
            </span>
          </Link>
        ))}
      </div>
    </>
  )
}
