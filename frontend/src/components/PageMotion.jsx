export default function PageMotion({ children, className = '', as: Tag = 'div' }) {
  return <Tag className={`page-motion ${className}`.trim()}>{children}</Tag>
}
