import { useEffect, useRef, useState } from 'react'
import {
  ArrowRight,
  BrainCircuit,
  Scale,
  ShieldAlert,
  Wallet,
} from 'lucide-react'
import './match-disclaimer.css'

export default function MatchDisclaimer() {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const [checked, setChecked] = useState(false)
  const [accepted, setAccepted] = useState(false)

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return
    dialog.showModal()
    return () => dialog.close()
  }, [])

  if (accepted) return null

  return (
    <dialog
      ref={dialogRef}
      className="match-disclaimer"
      aria-labelledby="match-disclaimer-title"
      aria-describedby="match-disclaimer-intro"
      onCancel={(event) => event.preventDefault()}
    >
      <div className="match-disclaimer-heading">
        <span className="match-disclaimer-heading-icon" aria-hidden="true">
          <ShieldAlert size={25} />
        </span>
        <div>
          <h2 id="match-disclaimer-title">
            Thông báo &amp; Miễn trừ trách nhiệm
          </h2>
          <p>Vui lòng đọc trước khi xem phân tích</p>
        </div>
      </div>

      <div className="match-disclaimer-content">
        <p id="match-disclaimer-intro">
          OddAI sử dụng trí tuệ nhân tạo (AI) và dữ liệu thống kê để hỗ trợ phân
          tích, nhận định và dự đoán diễn biến các trận đấu bóng đá.
        </p>
        <div className="match-disclaimer-point">
          <BrainCircuit
            className="match-disclaimer-green"
            size={23}
            aria-hidden="true"
          />
          <div>
            <h3>Kết quả phân tích không được bảo đảm</h3>
            <p>
              Mọi nhận định và dự đoán đều mang tính tham khảo, có thể không
              chính xác và không phải lời khuyên tài chính hoặc cá cược.
            </p>
          </div>
        </div>
        <div className="match-disclaimer-point">
          <Scale
            className="match-disclaimer-gold"
            size={23}
            aria-hidden="true"
          />
          <div>
            <h3>Cảnh báo pháp lý tại Việt Nam</h3>
            <p>
              Cá cược, đánh bạc trái phép có thể bị xử lý theo pháp luật Việt
              Nam. Điều 321 và Điều 322 Bộ luật Hình sự quy định về tội đánh bạc
              và tổ chức đánh bạc hoặc gá bạc.
            </p>
          </div>
        </div>
        <div className="match-disclaimer-point">
          <Wallet
            className="match-disclaimer-gold"
            size={23}
            aria-hidden="true"
          />
          <div>
            <h3>Tự chịu trách nhiệm về quyết định</h3>
            <p>
              OddAI không khuyến khích cá cược và không bảo đảm bất kỳ khoản lợi
              nhuận nào. Người dùng tự chịu trách nhiệm về quyết định và rủi ro
              phát sinh.
            </p>
          </div>
        </div>
      </div>

      <div className="match-disclaimer-actions">
        <label className="match-disclaimer-check">
          <input
            type="checkbox"
            checked={checked}
            onChange={(event) => setChecked(event.target.checked)}
          />
          <span>
            Tôi đã đọc, hiểu và đồng ý tiếp tục xem nội dung với mục đích tham
            khảo.
          </span>
        </label>
        <button
          type="button"
          disabled={!checked}
          onClick={() => setAccepted(true)}
        >
          Tôi đã hiểu – Xem phân tích{' '}
          <ArrowRight size={19} aria-hidden="true" />
        </button>
      </div>
    </dialog>
  )
}
