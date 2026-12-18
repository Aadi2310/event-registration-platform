const integrations = [
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-0.webp', 'Shopify'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-1.webp', 'WooCommerce'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-2.webp', 'WordPress'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-3.webp', 'Salesforce'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-4.webp', 'Magento'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-5.webp', 'Wix'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-6.webp', 'Stripe'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-7.webp', 'PayPal'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-8.webp', 'Google Analytics'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-9.webp', 'Google Ads'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-10.webp', 'Elementor'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-11.webp', 'Zapier'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-12.webp', 'OpenAI'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-13.webp', 'Make'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-14.webp', 'Eventbrite'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-15.webp', 'Outlook'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-16.webp', 'Typeform'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-17.webp', 'BigCommerce'],
  ['https://assets.21st.dev/42nd/studio/fc26efad07b46e029e8837691da24c5b4737e83201d0911ccb708335b99cbcf4/assets/logo-18.webp', 'Square'],
];

export default function App() {
  return <main>
    <section className="integrations" aria-labelledby="integrations-heading">
      <div className="introduction">
        <h2 id="integrations-heading">Brevo connects to the tools you already use</h2>
        <p>Brevo runs alongside more than 150 leading digital tools, from CRM to CMS, ecommerce, and more.</p>
      </div>
      <div className="marquee" aria-label="Compatible tools">
        {[0, 1].map(copy => <div className="logo-slide" key={copy} aria-hidden={copy === 1 ? true : undefined}>
          {integrations.map(([src, name]) => <img src={src} alt={name} width="87" height="64" key={name} draggable="false" />)}
        </div>)}
      </div>
      <div className="actions">
        <a className="integrations-link" href="https://www.brevo.com/integrations/">
          <span className="link-label">See integrations</span>
          <span className="arrow-wrapper" aria-hidden="true"><svg className="arrow" fill="none" viewBox="0 0 24 24"><path d="M23.6833 12C18.3838 12 14.0972 16.8855 14.0972 22.9253M23.5861 12C18.2866 12 14 7.11457 14 1.07471M24 12H0" stroke="currentColor" strokeWidth="2" /></svg></span>
        </a>
      </div>
    </section>
  </main>;
}
