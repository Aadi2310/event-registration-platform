import footer from './footer-data.json';
import './style.css';

// Original SVG assets, with an independently implemented editable layout.
function BrandIcon({ svg }) {
  return <span className="icon" aria-hidden="true" dangerouslySetInnerHTML={{ __html: svg }} />;
}
function FooterLink({ text, href }) {
  return <a className="footer-link" href={href}><span>{text}</span></a>;
}
export default function App() {
  const [brand, ...social] = footer.social;
  return <footer id="brevo-footer">
    <div className="footer-header">
      <a className="brand" href={brand.href} aria-label={brand.label}><BrandIcon svg={brand.svg} /></a>
      <ul className="social-links" aria-label="Social media">
        {social.map(item => <li key={item.label}><a href={item.href} aria-label={item.label} target="_blank" rel="noreferrer"><BrandIcon svg={item.svg} /></a></li>)}
      </ul>
    </div>
    <nav className="footer-columns" aria-label="Footer">
      {footer.groups.map(group => <div className="footer-column" key={group.title}>
        <h2>{group.title}</h2>
        <div className="column-links">{group.links.map(link => <FooterLink key={link.text} {...link} />)}</div>
      </div>)}
    </nav>
    <div className="footer-legal">
      {footer.legal.map(link => <FooterLink key={link.text} {...link} />)}
      <span>© Brevo 2026. All rights reserved</span>
    </div>
  </footer>;
}
