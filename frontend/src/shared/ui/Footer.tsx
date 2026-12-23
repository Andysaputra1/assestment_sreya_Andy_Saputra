import { version } from '../../../package.json'
import './Footer.css'

export default function Footer() {
  return (
    <footer className="custom-footer">
      <small className="copyright">© Management Aset versi {version}</small>
    </footer>
  )
}
