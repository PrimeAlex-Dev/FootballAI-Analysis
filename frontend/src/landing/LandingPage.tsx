import {
  ArrowRight,
  BarChart3,
  BrainCircuit,
  ChartNoAxesCombined,
  GitCompareArrows,
  ShieldCheck,
  Sparkles,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/Auth'
import './landing.css'

const features = [
  {
    icon: ChartNoAxesCombined,
    number: '01',
    title: 'Phong độ gần đây',
    description:
      'Nhìn lại những trận đã qua để hiểu nhịp thi đấu của từng đội.',
  },
  {
    icon: GitCompareArrows,
    number: '02',
    title: 'Lịch sử đối đầu',
    description: 'Đặt hai đội cạnh nhau và xem những lần gặp gỡ trước đó.',
  },
  {
    icon: BarChart3,
    number: '03',
    title: 'Dữ liệu trận đấu',
    description: 'Theo dõi thống kê, bảng xếp hạng và các góc nhìn từ dữ liệu.',
  },
  {
    icon: BrainCircuit,
    number: '04',
    title: 'Nhận định AI',
    description: 'Đọc nội dung nhận định đã được xuất bản cho từng trận đấu.',
  },
]

function MatchIllustration() {
  return (
    <div
      className="landing-visual"
      aria-label="Minh họa sân bóng và các lớp dữ liệu phân tích"
      role="img"
    >
      <div className="landing-visual-glow" />
      <svg
        className="landing-pitch"
        viewBox="0 0 560 460"
        fill="none"
        aria-hidden="true"
      >
        <defs>
          <linearGradient
            id="pitch-fill"
            x1="0"
            y1="0"
            x2="560"
            y2="460"
            gradientUnits="userSpaceOnUse"
          >
            <stop stopColor="#1d382a" />
            <stop offset="1" stopColor="#0b1713" />
          </linearGradient>
          <linearGradient
            id="route-line"
            x1="120"
            y1="370"
            x2="444"
            y2="120"
            gradientUnits="userSpaceOnUse"
          >
            <stop stopColor="#99ff33" stopOpacity="0.12" />
            <stop offset="1" stopColor="#99ff33" />
          </linearGradient>
        </defs>
        <rect
          x="35"
          y="28"
          width="490"
          height="405"
          rx="28"
          fill="url(#pitch-fill)"
          stroke="#496e50"
        />
        <rect
          x="72"
          y="64"
          width="416"
          height="333"
          rx="7"
          stroke="#739b73"
          strokeOpacity=".7"
          strokeWidth="2"
        />
        <path
          d="M280 64v333"
          stroke="#739b73"
          strokeOpacity=".7"
          strokeWidth="2"
        />
        <circle
          cx="280"
          cy="230.5"
          r="56"
          stroke="#739b73"
          strokeOpacity=".7"
          strokeWidth="2"
        />
        <circle cx="280" cy="230.5" r="3" fill="#739b73" />
        <path
          d="M72 159h62v143H72m416-143h-62v143h62M72 196h22v69H72m416-69h-22v69h22"
          stroke="#739b73"
          strokeOpacity=".7"
          strokeWidth="2"
        />
        <path
          className="landing-route-path"
          d="M127 326C168 294 161 190 235 217c68 25 66-77 126-65 35 7 47-17 81-49"
          stroke="url(#route-line)"
          strokeWidth="3"
          strokeLinecap="round"
          strokeDasharray="7 9"
        />
        <circle
          className="landing-pitch-node landing-pitch-node-one"
          cx="127"
          cy="326"
          r="9"
          fill="#99ff33"
        />
        <circle
          className="landing-pitch-node landing-pitch-node-two"
          cx="235"
          cy="217"
          r="9"
          fill="#99ff33"
        />
        <circle
          className="landing-pitch-node landing-pitch-node-three"
          cx="361"
          cy="152"
          r="9"
          fill="#99ff33"
        />
        <circle
          className="landing-pitch-ball"
          cx="442"
          cy="103"
          r="12"
          fill="#e7ffd2"
          stroke="#99ff33"
          strokeWidth="4"
        />
      </svg>
      <div
        className="landing-visual-card landing-visual-card-top"
        aria-hidden="true"
      >
        <span className="landing-visual-card-icon">
          <BarChart3 size={18} />
        </span>
        <span>
          <small>DỮ LIỆU TRẬN ĐẤU</small>
          <strong>Đọc rõ từng chỉ số</strong>
        </span>
      </div>
      <div
        className="landing-visual-card landing-visual-card-bottom"
        aria-hidden="true"
      >
        <span className="landing-visual-card-icon">
          <Sparkles size={18} />
        </span>
        <span>
          <small>GÓC NHÌN ODDAI</small>
          <strong>Hiểu sâu hơn trận đấu</strong>
        </span>
      </div>
      <div className="landing-visual-tag" aria-hidden="true">
        DATA • INSIGHT • FOOTBALL
      </div>
    </div>
  )
}

export default function LandingPage() {
  const { user, loading } = useAuth()
  const destination = user?.role === 'ADMIN' ? '/dashboard' : '/matches'

  return (
    <div className="landing-page">
      <header className="landing-header">
        <Link className="landing-brand" to="/" aria-label="OddAI — Trang chủ">
          <img src="/brand-mark.svg" alt="" width="38" height="38" />
          <span>
            Odd<strong>AI</strong>
          </span>
        </Link>
        <nav className="landing-nav" aria-label="Điều hướng trang chủ">
          <a href="#tim-hieu">Khám phá</a>
          {loading ? null : user ? (
            <Link className="landing-nav-action" to={destination}>
              Vào ứng dụng <ArrowRight size={16} />
            </Link>
          ) : (
            <Link className="landing-nav-action" to="/login">
              Đăng nhập <ArrowRight size={16} />
            </Link>
          )}
        </nav>
      </header>

      <main>
        <section className="landing-hero" aria-labelledby="landing-title">
          <div className="landing-hero-copy">
            <span className="landing-eyebrow">
              <span /> NỀN TẢNG PHÂN TÍCH BÓNG ĐÁ ODDAI
            </span>
            <h1 id="landing-title">
              Nhận định bóng đá bằng AI <span>Hiểu sâu từng trận đấu.</span>
            </h1>
            <p>
              Dữ liệu, phong độ, đối đầu và nhận định cùng nằm trong một nơi. Có
              thêm góc nhìn trước khi trái bóng lăn.
            </p>
            <div className="landing-actions">
              {loading ? (
                <span className="landing-auth-loading" role="status">
                  Đang kiểm tra đăng nhập...
                </span>
              ) : (
                <>
                  <Link
                    className="landing-button landing-button-primary"
                    to={user ? destination : '/register'}
                  >
                    {user ? 'Vào ứng dụng' : 'Tạo tài khoản miễn phí'}{' '}
                    <ArrowRight size={18} />
                  </Link>
                  {!user && (
                    <Link
                      className="landing-button landing-button-secondary"
                      to="/login"
                    >
                      Đăng nhập
                    </Link>
                  )}
                </>
              )}
            </div>
            <div className="landing-hero-footnote">
              <ShieldCheck size={17} />
              <span>Góc nhìn từ dữ liệu · Quyết định luôn là của bạn</span>
            </div>
          </div>
          <MatchIllustration />
        </section>

        <section
          className="landing-features"
          id="tim-hieu"
          aria-labelledby="landing-features-title"
        >
          <div className="landing-section-heading">
            <span className="landing-section-kicker">KHÁM PHÁ ODDAI</span>
            <h2 id="landing-features-title">
              Nhiều lớp dữ liệu. Một góc nhìn rõ hơn.
            </h2>
            <p>
              Đi từ những gì đã xảy ra trên sân đến nội dung nhận định của từng
              trận.
            </p>
          </div>
          <div className="landing-feature-grid">
            {features.map(({ icon: Icon, number, title, description }) => (
              <article className="landing-feature" key={number}>
                <div className="landing-feature-head">
                  <span className="landing-feature-icon">
                    <Icon size={23} />
                  </span>
                  <span className="landing-feature-number">{number}</span>
                </div>
                <h3>{title}</h3>
                <p>{description}</p>
              </article>
            ))}
          </div>
        </section>

        <section
          className="landing-closing"
          aria-labelledby="landing-closing-title"
        >
          <div>
            <span className="landing-section-kicker">SẴN SÀNG KHÁM PHÁ?</span>
            <h2 id="landing-closing-title">
              Xem bóng đá với nhiều góc nhìn hơn.
            </h2>
            <p>
              OddAI giúp bạn đọc trận đấu qua dữ liệu và nhận định, theo cách dễ
              theo dõi.
            </p>
          </div>
          {!loading && (
            <Link
              className="landing-button landing-button-primary"
              to={user ? destination : '/register'}
            >
              {user ? 'Vào ứng dụng' : 'Bắt đầu khám phá'}{' '}
              <ArrowRight size={18} />
            </Link>
          )}
        </section>
      </main>

      <footer className="landing-footer">
        <span>OddAI</span>
        <span>Nhận định bóng đá bằng AI – Hiểu sâu từng trận đấu</span>
      </footer>
    </div>
  )
}
