import BlackFridayPromotion from '../sections/black-friday-promotion/App.jsx'
import MainNavigation from '../sections/main-navigation/App.jsx'
import CustomerPlatformHero from '../sections/customer-platform-hero/App.jsx'
import CustomerTrustLogos from '../sections/customer-trust-logos/App.jsx'
import PlatformCapabilities from '../sections/platform-capabilities/App.jsx'
import AudienceEngagementChannels from '../sections/audience-engagement-channels/App.jsx'
import AuraAiAgents from '../sections/aura-ai-agents/App.jsx'
import SolutionsForEveryBusiness from '../sections/solutions-for-every-business/App.jsx'
import AwardsAndRecognition from '../sections/awards-and-recognition/App.jsx'
import CustomerSuccessStories from '../sections/customer-success-stories/App.jsx'
import Integrations from '../sections/integrations/App.jsx'
import SignupAndDemoCallTo from '../sections/signup-and-demo-call-to/App.jsx'
import Footer from '../sections/footer/App.jsx'

import '../sections/black-friday-promotion/style.css'
import '../sections/main-navigation/style.css'
import '../sections/customer-platform-hero/style.css'
import '../sections/customer-trust-logos/style.css'
import '../sections/platform-capabilities/style.css'
import '../sections/audience-engagement-channels/style.css'
import '../sections/aura-ai-agents/style.css'
import '../sections/solutions-for-every-business/style.css'
import '../sections/awards-and-recognition/style.css'
import '../sections/customer-success-stories/style.css'
import '../sections/integrations/style.css'
import '../sections/signup-and-demo-call-to/style.css'
import '../sections/footer/style.css'

const sections = [
  ['black-friday-promotion', BlackFridayPromotion],
  ['main-navigation', MainNavigation],
  ['customer-platform-hero', CustomerPlatformHero],
  ['customer-trust-logos', CustomerTrustLogos],
  ['platform-capabilities', PlatformCapabilities],
  ['audience-engagement-channels', AudienceEngagementChannels],
  ['aura-ai-agents', AuraAiAgents],
  ['solutions-for-every-business', SolutionsForEveryBusiness],
  ['awards-and-recognition', AwardsAndRecognition],
  ['customer-success-stories', CustomerSuccessStories],
  ['integrations', Integrations],
  ['signup-and-demo-call-to', SignupAndDemoCallTo],
  ['footer', Footer],
] as const

export default function BrevoLandingPage() {
  return <div className="brevo-landing-page">
    {sections.map(([name, Section]) => <div className={`${name}-root`} key={name}><Section /></div>)}
  </div>
}
