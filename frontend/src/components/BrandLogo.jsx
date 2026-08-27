export default function BrandLogo({ variant = 'full', className = '' }) {
  return (
    <img
      src="/logo.png"
      alt="Divine Campus Infotech"
      className={`brand-logo brand-logo--${variant} ${className}`.trim()}
      width={690}
      height={209}
      decoding="async"
    />
  )
}
