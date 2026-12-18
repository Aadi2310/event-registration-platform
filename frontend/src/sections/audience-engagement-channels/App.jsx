import React, {useEffect, useRef, useState} from 'react';

// Every card and asset is editable here. Illustrations are the source's public assets.
const channels = [
  {title:'Email marketing', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/Email-marketing.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-0.lottie', href:'https://www.brevo.com/features/email-marketing/'},
  {title:'SMS marketing', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/SMS-marketing.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-1.lottie', href:'https://www.brevo.com/features/sms-marketing/'},
  {title:'WhatsApp campaigns', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/WhatsApp.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-2.lottie', href:'https://www.brevo.com/features/whatsapp-campaigns'},
  {title:'Push notifications', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/Push-Notifications.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-3.lottie', href:'https://www.brevo.com/features/push/'},
  {title:'Loyalty', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/Loyalty.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-4.lottie', href:'https://www.brevo.com/products/loyalty/'},
  {title:'Mobile Wallet', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/Wallet.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-5.lottie', href:'https://www.brevo.com/features/wallet/'},
  {title:'Transactional messaging', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/Transactional-Messaging.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-6.lottie', href:'https://www.brevo.com/products/transactional-email/'},
  {title:'VoIP Phone', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/Phone.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-7.lottie', href:'https://www.brevo.com/features/phone'},
  {title:'Live chat', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/Live-Chat.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-8.lottie', href:'https://www.brevo.com/features/live-chat'},
  {title:'Chatbot', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/Chatbot.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-9.lottie', href:'https://www.brevo.com/features/chatbot'},
  {title:'Meetings', image:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/Meetings.webp', motion:'https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/channel-10.lottie', href:'https://www.brevo.com/features/meetings'},
];
let runtime;
function loadRuntime() {
  if (!runtime) runtime = import('./vendor/dotlottie.js').then(module => {
    module.DotLottie.setWasmUrl('https://assets.21st.dev/42nd/studio/de4b2f8bf80d40d340398905968b5ab6132c3819e87b8e902323eddf0920ae8a/assets/dotlottie-player.wasm');
    return module.DotLottie;
  });
  return runtime;
}
function Animation({src}) {
  const canvas = useRef(null);
  useEffect(() => {
    let cancelled = false, player;
    loadRuntime().then(DotLottie => {
      if (!cancelled) player = new DotLottie({canvas:canvas.current,src,autoplay:true,loop:true});
    });
    return () => {cancelled = true; player?.destroy();};
  }, [src]);
  return <canvas ref={canvas} width="150" height="150" />;
}
function Card({channel}) {
  const image = useRef(null);
  const [visible, setVisible] = useState(false);
  const [hovered, setHovered] = useState(false);
  useEffect(() => {
    const observer = new IntersectionObserver(([entry]) => setVisible(entry.isIntersecting), {threshold:.1});
    observer.observe(image.current);
    return () => observer.disconnect();
  }, []);
  return <li className="card">
    <a href={channel.href} aria-label={'learn more about '+channel.title} onMouseEnter={()=>setHovered(true)} onMouseLeave={()=>setHovered(false)}>
      <h3>{channel.title}</h3>
      <div ref={image} className={'illustration'+(hovered?' playing':'')}>
        {(visible || hovered) && <div className="motion"><Animation src={channel.motion}/></div>}
        <img src={channel.image} alt={channel.title} aria-hidden="true" width="150" height="150" />
      </div>
    </a>
  </li>;
}
function Arrow({left,shown,onClick}) {
  return <button className={'arrow '+(left?'left':'right')+(!shown?' hidden':'')} aria-label={left?'Scroll left':'Scroll right'} aria-hidden={!shown} tabIndex={shown?0:-1} aria-controls="slider-container" onClick={onClick}>
    <svg width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true"><path d="M15.7888 7.99999C12.2559 7.99999 9.39811 11.1302 9.39811 15M15.7241 8.00001C12.1911 8.00001 9.33333 4.86982 9.33333 1M16 8.00001H0" stroke="currentColor" strokeWidth="2"/></svg>
  </button>;
}
export default function App(){
  const slider = useRef(null);
  const [position,setPosition] = useState({left:false,right:true,start:1,end:6});
  useEffect(()=>{
    const e=slider.current;
    function update(){
      const bounds=e.getBoundingClientRect();
      const cards=[...e.children].map((c,i)=>({i,r:c.getBoundingClientRect()})).filter(c=>c.r.right>=bounds.left&&c.r.left<=bounds.right);
      setPosition({left:e.scrollLeft>0,right:e.scrollLeft+e.clientWidth<e.scrollWidth-1,start:(cards[0]?.i??0)+1,end:(cards.at(-1)?.i??0)+1});
    }
    let timer;
    const onScroll=()=>{clearTimeout(timer);timer=setTimeout(update,100);};
    const observer=new ResizeObserver(update); observer.observe(e);e.addEventListener('scroll',onScroll);update();
    return ()=>{clearTimeout(timer);observer.disconnect();e.removeEventListener('scroll',onScroll);};
  },[]);
  function move(direction,keyboard=false){
    const e=slider.current, cardWidth=e.firstElementChild.offsetWidth;
    if(keyboard){e.scrollBy({left:direction*(cardWidth+24),behavior:'smooth'});return;}
    if(Math.floor((e.offsetWidth+24)/(cardWidth+24))<3){
      const bounds=e.getBoundingClientRect();
      const visible=[...e.children].filter(c=>{const r=c.getBoundingClientRect();return r.right>=bounds.left&&r.left<=bounds.right;});
      (direction<0?visible[0]:visible.at(-1)).scrollIntoView({behavior:'smooth',block:'center',inline:'center'});
    }else e.scrollBy({left:direction*(e.offsetWidth-cardWidth),behavior:'smooth'});
  }
  return <main><section className="audience-section" aria-labelledby="interactive-heading">
    <div className="heading"><h2 id="interactive-heading">Engage your audience your way</h2></div>
    <div className={'carousel'+(position.left?' scrolled':'')} role="region" aria-roledescription="carousel" aria-label="Interactive Feature slider">
      <ul ref={slider} id="slider-container" aria-describedby="slider-instructions" onKeyDown={e=>{if(e.key==='ArrowRight'||e.key==='ArrowLeft'){e.preventDefault();move(e.key==='ArrowRight'?1:-1,true);}}}>
        {channels.map(channel=><Card key={channel.title} channel={channel}/>)}
      </ul>
      <Arrow left shown={position.left} onClick={()=>move(-1)}/><Arrow shown={position.right} onClick={()=>move(1)}/>
      <div id="slider-instructions" className="sr-only">Use arrow keys to navigate between slider cards</div>
      <div className="sr-only" aria-live="polite">Cards {position.start} to {position.end} of 11 are visible.</div>
    </div>
  </section></main>;
}
