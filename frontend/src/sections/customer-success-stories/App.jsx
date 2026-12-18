const stories = [
  {
    image: 'https://assets.21st.dev/42nd/studio/72afc959b37fcbf4f40755c8b887b1d1d5a3cf8ee67fdb48e5358704ebc47523/assets/adbloom.webp',
    title: 'Adbloom grows revenue by $1M/year',
    description: 'Discover how this marketing agency used Brevo’s all-in-one platform to turn their Ed-Tech business into a major growth engine.',
    href: 'https://www.brevo.com/resources/success-story-adbloom/',
  },
  {
    image: 'https://assets.21st.dev/42nd/studio/72afc959b37fcbf4f40755c8b887b1d1d5a3cf8ee67fdb48e5358704ebc47523/assets/buffalo.webp',
    title: 'Buffalo Grill achieves 47% repeat restaurant visits',
    description: 'After digitizing their loyalty program with Brevo, this popular restaurant chain activated 500K loyalty cards in just 6 months.',
    href: 'https://www.brevo.com/resources/success-story-buffalo-grill/',
  },
  {
    image: 'https://assets.21st.dev/42nd/studio/72afc959b37fcbf4f40755c8b887b1d1d5a3cf8ee67fdb48e5358704ebc47523/assets/suntransfers.webp',
    title: 'Suntransfers drives 40% revenue growth with Brevo',
    description: 'By personalizing the entire traveler journey with advanced segmentation, this airline boosted both revenue and open rates.',
    href: 'https://www.brevo.com/resources/success-story-suntransfers/',
  },
];

export default function App() {
  return (
    <main>
      <section className="success-stories" aria-labelledby="stories-heading">
        <h2 id="stories-heading">Real stories, real success</h2>
        <div className="stories-grid">
          {stories.map(story => (
            <article className="story-card" key={story.href}>
              <img src={story.image} alt={`${story.title} image`} width="400" height="230" />
              <div className="story-content">
                <span className="story-tag">SUCCESS STORY</span>
                <h3><a href={story.href}>{story.title}</a></h3>
                <div className="story-description"><span>{story.description}</span></div>
              </div>
            </article>
          ))}
        </div>
      </section>
    </main>
  );
}
