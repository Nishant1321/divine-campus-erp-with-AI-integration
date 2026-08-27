export function apiErrorMessage(err, fallback = 'Request failed') {
  const data = err?.response?.data
  if (!data) return fallback
  const firstValidation = data.validationErrors?.[0]?.message
  return firstValidation || data.message || fallback
}
