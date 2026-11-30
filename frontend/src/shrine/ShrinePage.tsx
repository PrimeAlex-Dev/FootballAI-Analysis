import { useEffect, useRef, useState } from 'react'
import { ArrowLeft, Copy, Download, Flame, Sparkles } from 'lucide-react'
import { Link } from 'react-router-dom'
import { fortunes, type Fortune } from './fortunes'
import './shrine.css'

const ACCOUNT_NUMBER = '0786871062'
const QR_PATH = '/shrine/mb-bank-qr.png'
const PRAYER_COOLDOWN = 20_000
const FORTUNE_COOLDOWN = 6_000
const URL_PATTERN = /(?:https?:\/\/|www\.|\b[\w-]+\.(?:com|net|org|vn)\b)/i
const BLOCKED_WORDS = /\b(?:dit me|du ma|dmm|dm|con cho|do ngu)\b/i

export default function ShrinePage() {
  const [prayer, setPrayer] = useState('')
  const [prayerError, setPrayerError] = useState('')
  const [prayerMessage, setPrayerMessage] = useState('')
  const [incenseLit, setIncenseLit] = useState(false)
  const [prayerReady, setPrayerReady] = useState(true)
  const [fortuneReady, setFortuneReady] = useState(true)
  const [shaking, setShaking] = useState(false)
  const [fortune, setFortune] = useState<Fortune | null>(null)
  const [copyMessage, setCopyMessage] = useState('')
  const lastFortune = useRef<number | null>(null)
  const timers = useRef<ReturnType<typeof setTimeout>[]>([])

  useEffect(() => () => timers.current.forEach(clearTimeout), [])

  function schedule(callback: () => void, delay: number) {
    timers.current.push(setTimeout(callback, delay))
  }

  function lightIncense() {
    const text = prayer.trim()
    if (!text) {
      setPrayerError('Hãy nhập một lời khấn ngắn trước khi thắp nhang.')
      return
    }
    if (text.length > 200) {
      setPrayerError('Lời khấn tối đa 200 ký tự.')
      return
    }
    const normalized = text
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .replace(/đ/gi, 'd')
    if (URL_PATTERN.test(text) || BLOCKED_WORDS.test(normalized)) {
      setPrayerError('Lời khấn không nhận quảng cáo hoặc lời lẽ xúc phạm.')
      return
    }
    setPrayerError('')
    setPrayer('')
    setPrayerReady(false)
    setIncenseLit(true)
    setPrayerMessage(
      'Đã thắp nhang. Chúc bạn một ngày bình an và nhiều niềm vui!',
    )
    schedule(() => setPrayerReady(true), PRAYER_COOLDOWN)
    schedule(() => setIncenseLit(false), 8_000)
  }

  function drawFortune() {
    if (!fortuneReady || shaking) return
    setFortuneReady(false)
    setShaking(true)
    setFortune(null)
    schedule(() => {
      const choices = fortunes.length - (lastFortune.current === null ? 0 : 1)
      let index = Math.floor(Math.random() * choices)
      if (lastFortune.current !== null && index >= lastFortune.current)
        index += 1
      lastFortune.current = index
      setFortune(fortunes[index])
      setShaking(false)
    }, 750)
    schedule(() => setFortuneReady(true), FORTUNE_COOLDOWN)
  }

  async function copyAccount() {
    try {
      await navigator.clipboard.writeText(ACCOUNT_NUMBER)
      setCopyMessage('Đã sao chép số tài khoản.')
    } catch {
      setCopyMessage(
        'Không sao chép được. Bạn có thể chọn số tài khoản ở trên.',
      )
    }
  }

  return (
    <div className="shrine-page">
      <Link className="shrine-back" to="/matches">
        <ArrowLeft size={17} /> Trở về trận đấu
      </Link>

      <section className="shrine-hero" aria-labelledby="shrine-title">
        <img
          src="/shrine/than-tai-ong-dia.png"
          alt="Minh họa Thần Tài và Ông Địa bên bàn thờ truyền thống"
          className="shrine-hero-art"
        />
        <div className="shrine-hero-copy">
          <span className="shrine-kicker">GÓC VUI CỦA CỘNG ĐỒNG ODDAI</span>
          <h1 id="shrine-title">
            Miếu Tài Lộc <em>OddAI</em>
          </h1>
          <p>Ghé miếu cầu may · Xin quẻ đầu ngày · Tùy tâm góp lộc.</p>
          <span className="shrine-hero-note">
            Một góc nghỉ giữa những trận cầu. Thắp nén nhang, nhận một lời chúc
            vui rồi tiếp tục ngày mới với tinh thần thật tốt.
          </span>
        </div>
      </section>

      <section className="shrine-donation" aria-labelledby="donation-title">
        <div className="shrine-donation-copy">
          <span className="shrine-overline">01 · TÙY TÂM GÓP LỘC</span>
          <h2 id="donation-title">Góp chút lộc, nuôi OddAI lớn mạnh</h2>
          <p>
            OddAI được xây dựng để mang đến những góc nhìn bóng đá dựa trên dữ
            liệu. Nếu thấy website hữu ích, anh em có thể mời đội ngũ một ly cà
            phê để tiếp thêm động lực duy trì và phát triển dự án.
          </p>
          <p>
            Ủng hộ hoàn toàn tự nguyện. Thắp nhang và xin quẻ luôn miễn phí,
            không phụ thuộc vào việc chuyển khoản.
          </p>
          <div className="shrine-bank">
            <span>MB BANK</span>
            <strong>NGUYEN THANH HUY</strong>
            <div className="shrine-account">
              <code>{ACCOUNT_NUMBER}</code>
              <button
                type="button"
                onClick={() => void copyAccount()}
                aria-label="Sao chép số tài khoản"
              >
                <Copy size={18} /> Sao chép
              </button>
            </div>
            <span className="shrine-copy-status" role="status">
              {copyMessage}
            </span>
          </div>
          <p className="shrine-thanks">
            Cảm ơn bạn đã ghé miếu và đồng hành cùng OddAI.
          </p>
        </div>
        <div className="shrine-qr-panel">
          <div className="shrine-qr-frame">
            <img
              src={QR_PATH}
              alt="Mã QR chuyển khoản MB Bank cho NGUYEN THANH HUY, tài khoản 0786871062"
            />
          </div>
          <span>Quét mã bằng ứng dụng ngân hàng</span>
          <a
            href={QR_PATH}
            download="oddai-mb-bank-qr.png"
            className="shrine-download"
          >
            <Download size={17} /> Lưu mã QR
          </a>
        </div>
      </section>

      <div className="shrine-interactions">
        <section className="shrine-card" aria-labelledby="prayer-title">
          <div className="shrine-card-heading">
            <span className="shrine-card-icon">
              <Flame size={21} />
            </span>
            <div>
              <span className="shrine-overline">02 · GỬI ĐIỀU TỐT ĐẸP</span>
              <h2 id="prayer-title">Thắp nhang, khấn nguyện</h2>
            </div>
          </div>
          <p>Viết một điều bạn mong cho bóng đá, công việc hoặc cuộc sống.</p>
          <label className="shrine-label" htmlFor="shrine-prayer">
            Lời khấn của bạn
          </label>
          <textarea
            id="shrine-prayer"
            value={prayer}
            maxLength={200}
            rows={4}
            placeholder="Ví dụ: Mong đội nhà chơi hay và tuần này mọi việc thuận lợi..."
            onChange={(event) => {
              setPrayer(event.target.value)
              setPrayerError('')
            }}
            aria-describedby="prayer-count prayer-error"
          />
          <div className="shrine-input-meta">
            <span id="prayer-error" role="alert">
              {prayerError}
            </span>
            <span id="prayer-count">{prayer.length}/200</span>
          </div>
          <button
            className="shrine-primary"
            type="button"
            onClick={lightIncense}
            disabled={!prayerReady}
          >
            <Flame size={18} />
            {prayerReady ? 'Thắp nhang' : 'Chờ một chút...'}
          </button>
          <div
            className={`shrine-incense ${incenseLit ? 'is-lit' : ''}`}
            aria-hidden="true"
          >
            <span className="shrine-smoke" />
            <span className="shrine-stick" />
            <span className="shrine-ember" />
            <span className="shrine-urn" />
          </div>
          {prayerMessage && (
            <p className="shrine-result" role="status">
              {prayerMessage}
            </p>
          )}
        </section>

        <section className="shrine-card" aria-labelledby="fortune-title">
          <div className="shrine-card-heading">
            <span className="shrine-card-icon">
              <Sparkles size={21} />
            </span>
            <div>
              <span className="shrine-overline">03 · MỘT CHÚT MAY MẮN</span>
              <h2 id="fortune-title">Lắc xăm, xin quẻ</h2>
            </div>
          </div>
          <p>
            Lắc ống xăm để nhận một thông điệp vui. Mỗi quẻ là một lời nhắc nhẹ
            nhàng, không phải dự đoán tương lai hay kết quả bóng đá.
          </p>
          <div
            className={`shrine-fortune-tube ${shaking ? 'is-shaking' : ''}`}
            aria-hidden="true"
          >
            <span className="shrine-fortune-sticks" />
            <span className="shrine-tube-body">LỘC</span>
          </div>
          <button
            className="shrine-primary"
            type="button"
            onClick={drawFortune}
            disabled={!fortuneReady || shaking}
          >
            <Sparkles size={18} />
            {shaking
              ? 'Đang lắc xăm...'
              : fortuneReady
                ? 'Xin một quẻ'
                : 'Đợi quẻ tiếp theo...'}
          </button>
          <div className="shrine-fortune-slot" role="status" aria-live="polite">
            {fortune ? (
              <div className="shrine-fortune-card" key={fortune.name}>
                <span>{fortune.tier}</span>
                <h3>{fortune.name}</h3>
                <p>{fortune.message}</p>
              </div>
            ) : (
              <p>
                {shaking
                  ? 'Một thẻ quẻ đang đến...'
                  : 'Quẻ của bạn sẽ xuất hiện tại đây.'}
              </p>
            )}
          </div>
        </section>
      </div>
    </div>
  )
}
