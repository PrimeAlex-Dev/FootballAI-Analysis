export const passwordRuleMessage =
  'Mật khẩu phải có 6–12 ký tự, gồm ít nhất một chữ cái và một chữ số.'

export function validNewPassword(value: string) {
  return (
    value.length >= 6 &&
    value.length <= 12 &&
    /\p{L}/u.test(value) &&
    /\p{Nd}/u.test(value)
  )
}
