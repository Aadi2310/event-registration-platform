const customers = [
  { name: 'eBay', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-ebay-2.webp' },
  { name: 'Louis Vuitton', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-louis-vuitton.webp' },
  { name: 'US Youth Soccer', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/ClientlogoUSYouthSoccer.webp' },
  { name: 'Nestlé', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-nestle.webp' },
  { name: 'Epic Games', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-EpicGames.webp' },
  { name: 'IKEA', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-Ikea.webp' },
  { name: 'Feu Vert', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-feu-vert.webp' },
  { name: 'Michelin', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-michelin.webp' },
  { name: 'Ashley Stewart', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-ashleystewart.webp' },
  { name: 'Restaurant', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-Restaurant.webp' },
  { name: 'H&M Foundation', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-h-m-foundation.webp' },
  { name: 'GoNoodle', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-Gonoodle.webp' },
  { name: 'Volkswagen', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-Volkswagen.webp' },
  { name: 'Dynata', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-dynata.webp' },
  { name: 'Bodybuilding.com', image: 'https://assets.21st.dev/42nd/studio/944d75a55ca327a5a399d77d576720e34c787ded00a88ad4299cbcbee3c4d85d/assets/Clientlogo-bodybuilding.webp' },
];

export default function App() {
  return (
    <main className="customer-container">
      <section className="customer-trust" aria-labelledby="trust-heading">
        <h2 id="trust-heading">Join 600,000+ customers around the world who trust Brevo</h2>
        <div className="logo-window">
          <div className="logo-slider">
            {[0, 1].map(copy => (
              <div className="logo-slide" key={copy} aria-hidden={copy === 1 ? true : undefined}>
                {customers.map(customer => <img key={customer.name} src={customer.image} alt={copy === 0 ? customer.name : ''} width="76" height="56" draggable="false" />)}
              </div>
            ))}
          </div>
        </div>
      </section>
    </main>
  );
}
