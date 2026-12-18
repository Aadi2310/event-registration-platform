const awards = [
  { src: 'https://assets.21st.dev/42nd/studio/daec67e4b6071ea2efa2840a041ff255593936dd30a7cf0bf88abe16e72bf098/assets/Capterra-Ease-Use-2026.webp', alt: 'Capterra Ease of Use 2026 award badge' },
  { src: 'https://assets.21st.dev/42nd/studio/daec67e4b6071ea2efa2840a041ff255593936dd30a7cf0bf88abe16e72bf098/assets/TransactionalEmail_BestUsability_Small-Business_Total.svg', alt: 'G2 Summer 2026 Best Usability — Small Business' },
  { src: 'https://assets.21st.dev/42nd/studio/daec67e4b6071ea2efa2840a041ff255593936dd30a7cf0bf88abe16e72bf098/assets/EmailMarketing_Leader_Mid-Market_Americas_Leader.svg', alt: 'G2 Summer 2026 Americas Regional Leader — Mid-Market' },
  { src: 'https://assets.21st.dev/42nd/studio/daec67e4b6071ea2efa2840a041ff255593936dd30a7cf0bf88abe16e72bf098/assets/Personalization_Leader_Mid-Market_Leader.svg', alt: 'G2 Summer 2026 Leader — Mid-Market' },
  { src: 'https://assets.21st.dev/42nd/studio/daec67e4b6071ea2efa2840a041ff255593936dd30a7cf0bf88abe16e72bf098/assets/TransactionalEmail_Leader_Small-Business_Europe_Leader.svg', alt: 'G2 Summer 2026 Europe Regional Leader — Small Business' },
  { src: 'https://assets.21st.dev/42nd/studio/daec67e4b6071ea2efa2840a041ff255593936dd30a7cf0bf88abe16e72bf098/assets/Software_advice_Front_Runners_2026_badge.webp', alt: 'Software Advice Front Runners 2026 award badge' },
];

export default function App() {
  return (
    <main>
      <section className="awards" aria-labelledby="awards-heading">
        <div className="awards-panel">
          <h2 id="awards-heading">Awarded for excellence</h2>
          <div className="award-badges">
            {awards.map(award => <img key={award.src} src={award.src} alt={award.alt} width="120" height="120" />)}
          </div>
        </div>
      </section>
    </main>
  );
}
