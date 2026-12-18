const Arrow = () => <span className="arrow-wrap" aria-hidden="true"><svg width="16" height="16" viewBox="0 0 16 16" fill="none"><path d="M15.7888 7.99999C12.2559 7.99999 9.39811 11.1302 9.39811 15M15.7241 8.00001C12.1911 8.00001 9.33333 4.86982 9.33333 1M16 8.00001H0" stroke="currentColor" strokeWidth="2"/></svg></span>;

export default function App() {
  return <main>
    <section className="signup-cta" aria-labelledby="cta-heading">
      <div className="cta-container">
        <div className="cta-head">
          <h2 id="cta-heading">Ready to grow with Brevo?</h2>
          <p>Connect with customers, convert more leads, and drive repeat business — all from one platform.</p>
        </div>
        <div className="cta-footer">
          <div className="cta-buttons">
            <a className="cta-button primary" href="https://onboarding.brevo.com/account/register"><span className="button-label">Sign up free</span><Arrow /></a>
            <a className="cta-button secondary" href="https://www.brevo.com/enterprise/contact-us/?utm_term=homepage-cta"><span className="button-label">Get a demo</span><Arrow /></a>
          </div>
          <span className="cta-note">No credit card required.</span>
        </div>
      </div>
    </section>
  </main>;
}
