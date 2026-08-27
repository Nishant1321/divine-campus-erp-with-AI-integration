import BrandLogo from './BrandLogo'

export default function AuthShell({ children }) {
  return (
    <div className="login-page">
      <div className="login-aurora" aria-hidden="true" />
      <div className="login-aurora login-aurora--late" aria-hidden="true" />

      <section className="login-hero">
        <div className="brand-lockup">
          <BrandLogo variant="full" />
        </div>
        <p className="eyebrow">Multi-tenant campus ERP</p>
        <h1>Divine Campus Infotech</h1>
        <p className="lede">
          Super admin stays on a fixed platform login. Colleges and students create an account first;
          after admin verification they sign in to their own tenant.
        </p>
        <div className="login-trust">
          <span className="trust-chip">JWT + RBAC</span>
          <span className="trust-chip">Per-tenant data</span>
          <span className="trust-chip">Signup then login</span>
        </div>
      </section>

      {children}
    </div>
  )
}
