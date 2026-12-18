import React, {useEffect, useRef, useState} from 'react';

const solutions = [
  {name:'Small Business', label:'FOR ENTREPRENEURS & SMALL BUSINESSES', title:'Powerful tools, simple setup', description:'Start fast. Grow confidently. Launch polished campaigns without complexity.', items:['Drag-and-drop campaign editor','Ready-to-use templates','No-code marketing automation','Advanced segmentation including web tracking'], cta:'Explore Brevo for SMBs', href:'https://www.brevo.com/solutions/small-business', image:'https://assets.21st.dev/42nd/studio/efbe12cdf701b378690c09690b1cc0dd3226008056b699f4a1273e421099a54a/assets/smb.webp', alt:'Vintage Camper Trailers customer testimonial'},
  {name:'Enterprise',label:'FOR ENTERPRISE',title:'Enterprise power, built for agility',description:'Unify your customer data and communication channels with enterprise-grade control.',items:['Omnichannel at scale: Email, SMS, WhatsApp, Push, Wallet, Ads','Customer data platform: Custom objects, data preparation & BI','Multi-entity governance: SSO, sub-accounts & centralized control','Dedicated partnership: Onboarding, SLAs & Customer Success Manager'],cta:'Explore Brevo Enterprise',href:'https://www.brevo.com/solutions/enterprise',image:'https://assets.21st.dev/42nd/studio/efbe12cdf701b378690c09690b1cc0dd3226008056b699f4a1273e421099a54a/assets/enterprise.webp',alt:'KFC customer testimonial'},
  {name:'Developers',label:'FOR DEVELOPERS',title:'Reliable APIs, seamless integrations',description:'Send transactional email, SMS, and WhatsApp—on time and at scale.',items:['SDKs and integrations for major CMS and commerce platforms','Inbound & outbound webhooks','99.9% uptime','Inbound parsing'],cta:'Access Developer Hub',href:'https://developers.brevo.com/',image:'https://assets.21st.dev/42nd/studio/efbe12cdf701b378690c09690b1cc0dd3226008056b699f4a1273e421099a54a/assets/developers.webp',alt:'Heylo customer testimonial'}
];

export default function App(){
  const [selected,setSelected]=useState(0),[open,setOpen]=useState(false),[indicator,setIndicator]=useState({left:5,width:162});
  const buttons=useRef([]),menu=useRef(null), data=solutions[selected];
  useEffect(()=>{const measure=()=>{const b=buttons.current[selected];if(b)setIndicator({left:b.offsetLeft,width:Math.round(b.offsetWidth)});};measure();document.fonts.ready.then(measure);window.addEventListener('resize',measure);return()=>window.removeEventListener('resize',measure)},[selected]);
  useEffect(()=>{const close=e=>{if(menu.current&&!menu.current.contains(e.target))setOpen(false)};document.addEventListener('pointerdown',close);return()=>document.removeEventListener('pointerdown',close)},[]);
  function choose(i){setSelected(i);setOpen(false)}
  return <main><section className="solutions" aria-labelledby="solutions-title">
    <h2 id="solutions-title">Built for every business — from the first send to enterprise</h2>
    <div className="desktop-tabs"><div className="tabs" role="tablist" aria-label="Business solutions">
      <div className="indicator" style={indicator}/>
      {solutions.map((s,i)=><button key={s.name} ref={e=>buttons.current[i]=e} role="tab" aria-selected={selected===i} aria-controls="solution-panel" tabIndex={selected===i?0:-1} onClick={()=>choose(i)} onKeyDown={e=>{if(['ArrowLeft','ArrowRight','Home','End'].includes(e.key)){e.preventDefault();const n=e.key==='Home'?0:e.key==='End'?2:(i+(e.key==='ArrowRight'?1:2))%3;buttons.current[n].focus()}}}>{s.name}</button>)}
    </div></div>
    <div className="mobile-select" ref={menu} onKeyDown={e=>{if(e.key==='Escape')setOpen(false)}}>
      <div tabIndex={0} className="select-control" role="combobox" aria-label="Business solutions" aria-expanded={open} aria-controls="solution-options" onKeyDown={e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();setOpen(!open)}}} onClick={()=>setOpen(!open)}>{data.name}{open?<svg className="chevron" width="16" height="16" viewBox="0 0 16 16" aria-hidden="true"><path d="M4 10L8 6L12 10" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"/></svg>:<span role="button" tabIndex={0} aria-label="Clear selection" onClick={e=>{e.stopPropagation();choose(0)}} onKeyDown={e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();e.stopPropagation();choose(0)}}}><svg width="17" height="17" viewBox="0 0 17 17" aria-hidden="true"><path d="M.707 .707L14.942 14.942M1.139 15.374L15.374 1.139" stroke="currentColor" strokeWidth="2"/></svg></span>}</div>
      {open&&<div className="options" id="solution-options" role="listbox">{solutions.map((s,i)=><button key={s.name} role="option" aria-selected={selected===i} onClick={()=>choose(i)}>{s.name}</button>)}</div>}
    </div>
    <div id="solution-panel" className="panel" role="tabpanel">
      <div className="copy"><div className="intro"><span className="eyebrow">{data.label}</span><h3>{data.title}</h3></div>
      <div className="description"><p>{data.description}</p><ul>{data.items.map(item=><li key={item}>{item}</li>)}</ul><p/></div>
      <div className="cta-wrap"><a className="cta" href={data.href}><span className="cta-label">{data.cta}</span><span className="arrow-wrap" aria-hidden="true"><svg viewBox="0 0 16 16"><path d="M15.79 8c-3.53 0-6.39 3.13-6.39 7M15.72 8c-3.53 0-6.39-3.13-6.39-7M16 8H0" fill="none" stroke="currentColor" strokeWidth="2"/></svg></span></a></div>
      </div><picture><img src={data.image} alt={data.alt}/></picture>
    </div>
  </section></main>
}
