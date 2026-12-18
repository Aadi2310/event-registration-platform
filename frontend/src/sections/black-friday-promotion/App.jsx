import { useEffect, useState } from 'react';

// The deadline is editable; this matches the running source promotion.
const promotion = {
  deadline: '2026-11-29T23:00:00Z',
  offerUrl: 'https://www.brevo.com/offers/black-friday/',
  code: 'BREVOFRIDAY2026',
};

function remaining() {
  const total = Math.max(0, Math.ceil((Date.parse(promotion.deadline) - Date.now()) / 1000));
  return [Math.floor(total / 86400), Math.floor(total / 3600) % 24, Math.floor(total / 60) % 60, total % 60];
}

export default function App() {
  const [time, setTime] = useState(remaining);
  useEffect(() => {
    const timer = setInterval(() => setTime(remaining()), 1000);
    return () => clearInterval(timer);
  }, []);
  return (
    <main>
      <section className="promotion" aria-label="Black Friday promotion">
        <div className="promotion-copy">
          <h1>🔥 Black Friday</h1>
          <span className="description"><span className="description-text"><p><strong>30%</strong> off annual plans with the code <strong>{promotion.code}</strong></p>{'\n'}</span></span>
        </div>
        <div className="promotion-actions">
          <div className="countdown" role="timer" aria-label="Time remaining in the offer">
            <span className="offer-ends">Offer Ends</span>
            <div className="intervals">
              {['Days', 'Hours', 'Minutes', 'Seconds'].map((label, index) => (
                <span className="interval" key={label}><span className="number">{String(time[index]).padStart(2, '0')}</span><span className="unit">{label}</span></span>
              ))}
            </div>
          </div>
          <a className="discount-button" href={promotion.offerUrl}>
            <span className="button-label">Get the discount!</span>
            <span className="arrow-wrapper" aria-hidden="true"><svg width="16" height="16" viewBox="0 0 16 16" fill="none"><path d="M15.7888 8C12.2559 8 9.39811 11.1302 9.39811 15M15.7241 8C12.1911 8 9.33333 4.86982 9.33333 1M16 8H0" stroke="currentColor" strokeWidth="2" /></svg></span>
          </a>
        </div>
      </section>
    </main>
  );
}
