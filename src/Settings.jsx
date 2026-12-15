import React,{useEffect,useRef} from 'react';
export function SettingsDialog({prefs,theme,onTheme,onPrefs,onProfile,profileReady,onTour,onClose,storageError}){
 const ref=useRef(null);
 useEffect(()=>{const d=ref.current;if(d&&!d.open)d.showModal();return()=>{if(d?.open)d.close()}},[]);
 return <dialog ref={ref} className="tour-dialog settings-dialog" aria-labelledby="settings-title" onCancel={e=>{e.preventDefault();onClose()}}><section className="profile-content settings-content"><div className="section-head"><h2 id="settings-title">Configurações</h2><button className="plain" onClick={onClose}>Fechar</button></div><p className="muted">Preferências salvas neste navegador. O perfil permanece sincronizado na sua conta.</p>
 <section><h3>Aparência</h3><label>Tema<select value={theme} onChange={e=>onTheme(e.target.value)}><option value="light">Claro</option><option value="dark">Escuro</option><option value="system">Automático (sistema)</option></select></label></section>
 <section><h3>Privacidade</h3><label className="settings-check"><input type="checkbox" checked={prefs.hideHome} onChange={e=>onPrefs({hideHome:e.target.checked})}/> Ocultar valores da visão geral ao abrir</label><p className="muted">Não oculta extratos, relatórios ou outros módulos.</p></section>
 <section><h3>Alertas</h3><label>Antecedência dos vencimentos<select value={prefs.alertDays} onChange={e=>onPrefs({alertDays:Number(e.target.value)})}>{[3,7,15].map(n=><option key={n} value={n}>{n} dias</option>)}</select></label><p className="muted">Avisos internos. Notificações do dispositivo ainda não estão disponíveis.</p></section>
 <section><h3>Preferências financeiras</h3><label>Tela inicial<select value={prefs.startTab} onChange={e=>onPrefs({startTab:e.target.value})}>{[['home','Visão geral'],['entries','Extrato'],['accounts','Contas e cartões'],['planning','Planejamento'],['reports','Relatórios']].map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></label><p className="muted">Aplica-se no próximo acesso; não altera seus registros.</p></section>
 <section><h3>Conta</h3><button className="soft" disabled={!profileReady} onClick={onProfile}>Meu perfil</button></section>
 <section><h3>Sobre o Meu Analista</h3><p>Alpha 0.13.3 · Ambiente de homologação</p><button className="soft" onClick={onTour}>Rever introdução</button></section>
 {storageError&&<p className="error" role="alert">Não foi possível salvar localmente. As escolhas valem para esta sessão.</p>}<button onClick={onClose}>Concluir</button></section></dialog>
}
