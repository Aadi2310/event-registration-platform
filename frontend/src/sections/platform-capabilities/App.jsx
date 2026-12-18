import {useEffect, useRef, useState} from 'react';

const capabilities = [
  {label:'MULTICHANNEL MARKETING & AUTOMATION',title:'Grow your business easily',description:'Launch marketing campaigns in minutes and drive more revenue. Skip the learning curve with ready-made templates, guided automation and intuitive tools anyone can master.',link:'Learn more',href:'https://brevo.com/products/marketing-platform',image:'https://assets.21st.dev/42nd/studio/e09299f996093dd484101f620f4d116bbe7a49811874a95bedf3c3aebdd38f45/assets/multichannel.webp'},
  {label:'ALL-IN-ONE-SOLUTION',title:'Built to scale with you',description:'As your business expands, send more, automate more and engage across new channels . Manage the entire customer journey from one powerful platform—for marketing, sales, CRM and loyalty.',link:'Sign up free',href:'https://onboarding.brevo.com/account/register',image:'https://assets.21st.dev/42nd/studio/e09299f996093dd484101f620f4d116bbe7a49811874a95bedf3c3aebdd38f45/assets/all-in-one.webp'},
  {label:'AI-FIRST PLATFORM',title:'Accelerate with AI',description:'Work smarter and faster with Brevo AI. Optimize every campaign with personalized product recommendations, ideal send times, and clear insights into what drives results.',link:'Learn more',href:'https://www.brevo.com/features/ai',image:'https://assets.21st.dev/42nd/studio/e09299f996093dd484101f620f4d116bbe7a49811874a95bedf3c3aebdd38f45/assets/optimize.webp'}
];
function Arrow(){return <svg width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true"><path d="M15.7888 7.99999C12.2559 7.99999 9.39811 11.1302 9.39811 15M15.7241 8.00001C12.1911 8.00001 9.33333 4.86982 9.33333 1M16 8.00001H0" stroke="currentColor" strokeWidth="2"/></svg>}
export default function App(){
  const section=useRef(null);
  const [active,setActive]=useState(0);
  useEffect(()=>{
    const update=()=>{
      const rect=section.current.getBoundingClientRect();
      const rows=section.current.querySelectorAll('article');
      let next=0;
      rows.forEach((row,i)=>{if(row.getBoundingClientRect().top<=innerHeight/2) next=i;});
      // The isolated section has no following page content to scroll into.
      if(scrollY>0 && rect.bottom<=innerHeight+1) next=2;
      setActive(next);
    };
    window.addEventListener('scroll',update,{passive:true});
    window.addEventListener('resize',update);
    return ()=>{window.removeEventListener('scroll',update);window.removeEventListener('resize',update);};
  },[]);
  return <main><section className="capabilities" ref={section} aria-label="Platform capabilities">
    <div className="capabilities-inner"><div className="visuals" aria-hidden="true"><div className="sticky-visual">{capabilities.map((item,i)=><img className={active===i?'illustration active':'illustration'} src={item.image} alt="" key={item.title}/>)}</div></div>
    <div className="content">{capabilities.map((item,i)=><article className={active===i?'capability active':'capability'} key={item.title}>
      <img className="mobile-illustration" src={item.image} alt={item.title}/>
      <div className="copy"><span className="eyebrow">{item.label}</span><h2>{item.title}</h2><p>{item.description}</p><div className="link-wrap"><a href={item.href}><span className="link-label">{item.link}</span><Arrow/></a></div><div className="tags-space"/></div>
    </article>)}</div>
  </div></section></main>
}
