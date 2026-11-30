export interface Fortune {
  name: string
  tier: 'Đại Cát' | 'Cát' | 'Bình' | 'Cảnh Tỉnh'
  message: string
}

export const fortunes: Fortune[] = [
  {
    name: 'Lộc Về Cuối Trận',
    tier: 'Đại Cát',
    message:
      '90 phút chưa nói lên tất cả, phút bù giờ vẫn còn chuyện để kể. Cứ tận hưởng trận đấu, biết đâu đoạn kết lại khiến anh em bật cười sung sướng.',
  },
  {
    name: 'Thiên Thời Địa Lợi',
    tier: 'Đại Cát',
    message:
      'Phong độ sáng, lực lượng đủ, thế trận có cơ sở. Hôm nay Thần Tài nhắc nhẹ: thấy gì cũng phải kiểm chứng, nhưng gặp trận đáng xem thì đừng bỏ lỡ.',
  },
  {
    name: 'Mắt Sáng Soi Kèo',
    tier: 'Đại Cát',
    message:
      'Người khác nhìn tên tuổi, người có tâm nhìn phong độ. Ông Địa khen người biết đọc dữ liệu trước khi tin vào lời đồn.',
  },
  {
    name: 'Phúc Tinh Chiếu Rọi',
    tier: 'Đại Cát',
    message:
      'Trận hay không thiếu, chỉ sợ thiếu thời gian xem. Chúc anh em gặp đúng trận cầu hấp dẫn, đúng phút giây đáng nhớ.',
  },
  {
    name: 'Cầu Được Trận Hay',
    tier: 'Đại Cát',
    message:
      'Không cầu đội mạnh thắng đậm, chỉ mong trận đấu có bàn thắng đẹp, thế trận hấp dẫn và trọng tài đừng chiếm spotlight.',
  },
  {
    name: 'Tài Lộc Hanh Thông',
    tier: 'Đại Cát',
    message:
      'Thần Tài cười, Ông Địa gật đầu. Hôm nay xin ban cho anh em cái đầu tỉnh táo, đôi mắt tinh tường và một buổi xem bóng đá thật vui.',
  },
  {
    name: 'Kèo Thơm Chớ Vội',
    tier: 'Cát',
    message:
      'Kèo nhìn thơm chưa chắc đã ngon. Ngắm kỹ đội hình, phong độ và biến động tỷ lệ rồi hẵng kết luận. Chậm một nhịp đôi khi lại sáng mắt hơn.',
  },
  {
    name: 'Biết Người Biết Ta',
    tier: 'Cát',
    message:
      'Đội mạnh chưa chắc thắng dễ, đội yếu chưa chắc chịu thua. Muốn hiểu một trận đấu, hãy nhìn cả hai phía.',
  },
  {
    name: 'Hữu Duyên Cùng Bóng',
    tier: 'Cát',
    message:
      'Có những trận chẳng đặt kỳ vọng gì, cuối cùng lại hay không tưởng. Đôi khi niềm vui lớn nhất chỉ là được xem một trận bóng đáng nhớ.',
  },
  {
    name: 'Trăm Nghe Không Bằng Một Soi',
    tier: 'Cát',
    message:
      "Nghe thiên hạ bảo cửa trên chắc thắng, Ông Địa chỉ cười: 'Thế đã xem đội hình ra sân chưa?'",
  },
  {
    name: 'Thế Trận Khó Lường',
    tier: 'Cát',
    message:
      'Tỷ lệ chỉ là một phần câu chuyện. Trên sân còn chiến thuật, phong độ và những khoảnh khắc chẳng ai tính trước được.',
  },
  {
    name: 'Tâm An Xem Bóng',
    tier: 'Cát',
    message:
      'Trận đấu có thể căng, nhưng lòng người không nhất thiết phải căng theo. Pha cà phê, mở OddAI, xem bóng đá cho trọn niềm vui.',
  },
  {
    name: 'Cửa Trên Chưa Chắc',
    tier: 'Bình',
    message:
      'Đội bóng lớn bước ra sân không mang theo ba điểm trong túi. Đừng để danh tiếng che mất những con số trước mắt.',
  },
  {
    name: 'Tài Xỉu Vô Thường',
    tier: 'Bình',
    message:
      'Thống kê bàn thắng đẹp như tranh, nhưng bóng đá đâu phải phép cộng. Có hôm sút hai mươi quả vẫn chẳng thấy lưới rung.',
  },
  {
    name: 'VAR Định Càn Khôn',
    tier: 'Bình',
    message:
      "Đang mừng bàn thắng thì trọng tài đưa tay lên tai. Ông Địa bảo: 'Khoan ăn mừng, còn VAR nữa con ơi!'",
  },
  {
    name: 'Phút Chín Mươi Còn Dài',
    tier: 'Bình',
    message:
      'Dẫn hai bàn chưa chắc đã yên, bị dẫn một bàn chưa hẳn hết chuyện. Tiếng còi mãn cuộc mới là lời cuối cùng.',
  },
  {
    name: 'Danh Tiếng Chẳng Ghi Bàn',
    tier: 'Bình',
    message:
      'Áo đấu có thể đắt, đội hình có thể toàn sao, nhưng bàn thắng không tự xuất hiện chỉ vì cái tên trên ngực áo.',
  },
  {
    name: 'Chờ Đội Hình Ra Sân',
    tier: 'Bình',
    message:
      "Tin đồn đội hình bay đầy trên mạng. Thần Tài phán: 'Chưa có danh sách chính thức thì đừng vội tin như đinh đóng cột.'",
  },
  {
    name: 'Tham Một Hóa Không',
    tier: 'Cảnh Tỉnh',
    message:
      'Thấy kèo nào cũng muốn theo, cuối cùng chẳng biết mình đang tin vào điều gì. Ông Địa nhắc: không tham gia cũng là một lựa chọn.',
  },
  {
    name: 'Gỡ Gạc Là Đại Kỵ',
    tier: 'Cảnh Tỉnh',
    message:
      'Thua một trận đã buồn, nóng đầu muốn gỡ càng dễ mất kiểm soát. Thần Tài không bỏ đi đâu, chỉ mong con biết dừng đúng lúc.',
  },
  {
    name: 'Kèo Dễ Là Kèo Khó',
    tier: 'Cảnh Tỉnh',
    message:
      "Ai cũng bảo trận này dễ ăn. Ông Địa nghe xong liền hỏi: 'Dễ vậy sao nhà cái vẫn mở kèo?'",
  },
  {
    name: 'Đừng Tin Thánh Phán',
    tier: 'Cảnh Tỉnh',
    message:
      'Trên mạng có người bảo chắc thắng 100%. Thần Tài nghe xong cũng phải bật cười. Bóng đá mà chắc thế thì còn gì để xem!',
  },
  {
    name: 'Giữ Ví Giữ Tâm',
    tier: 'Cảnh Tỉnh',
    message:
      'Trận bóng chỉ kéo dài chín mươi phút, còn tiền trong ví phải lo cho cả tháng. Vui là chính, đừng để một trận đấu làm hỏng cả tuần.',
  },
  {
    name: 'Vạn Sự Tùy Duyên',
    tier: 'Cảnh Tỉnh',
    message:
      'Hôm nay soi mãi vẫn thấy mù mờ? Vậy thì cứ xem bóng đá thôi. Không phải trận nào cũng cần một quyết định, cũng chẳng phải ngày nào cũng cần có kèo.',
  },
]
