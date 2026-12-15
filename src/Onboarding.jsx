import React,{useEffect,useRef,useState} from 'react';
import {Brand,Icon} from './visual.jsx';
import {tourSteps} from './onboarding.js';
export function Onboarding({onFinish}){
 const [step,setStep]=useState(0),ref=useRef(null);
 const item=tourSteps[step],last=step===tourSteps.length-1;
 useEffect(()=>{const d=ref.current;if(d&&!d.open)d.showModal();return()=>{if(d?.open)d.close()}},[]);
 return <dialog ref={ref} className="tour-dialog" aria-labelledby="tour-title" onCancel={e=>{e.preventDefault();onFinish('home')}}>
 <div className="tour-layout"><div className="tour-illustration"><Brand/><div className="tour-art"><Icon name={item.icon} size={64}/></div><div><p className="tour-kicker">{item.label}</p><h2>{item.hint}</h2><p>{item.example}</p></div></div>
 <section className="tour-content"><div className="tour-top"><p className="eyebrow">COMECE COM O MEU ANALISTA</p><button type="button" className="plain" onClick={()=>onFinish('home')}>Pular</button></div><div className="tour-progress" aria-label={'Etapa '+(step+1)+' de '+tourSteps.length}>{tourSteps.map((_,i)=><span key={i} className={i<=step?'active':''}/>)}</div><p className="muted">{step+1} de {tourSteps.length}</p><h1 id="tour-title">{item.title}</h1><p className="tour-description">{item.description}</p>{last?<div className="tour-start"><p className="muted">Por onde você quer começar?</p><button onClick={()=>onFinish('accounts')}>Configurar contas e cartões</button><button className="soft" onClick={()=>onFinish('entries')}>Registrar movimentações</button><button className="soft" onClick={()=>onFinish('planning')}>Criar um planejamento</button><button className="plain" onClick={()=>onFinish('home')}>Ir para visão geral</button></div>:<button className="tour-next" onClick={()=>setStep(s=>Math.min(s+1,tourSteps.length-1))}>Continuar <Icon name="arrow" size={18}/></button>}{step>0&&<button className="plain" onClick={()=>setStep(s=>s-1)}>Voltar</button>}<small className="muted">A introdução não cria lançamentos. Você pode revê-la na visão geral.</small></section></div></dialog>
}
