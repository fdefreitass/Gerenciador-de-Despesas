export const formatMoney = cents => new Intl.NumberFormat('pt-BR',{style:'currency',currency:'BRL'}).format(cents/100);
export function parseCents(value) {
 const clean=value.trim().replace(/\s/g,'');
 if (!/^(?:\d{1,9})(?:[,.]\d{1,2})?$/.test(clean)) throw new Error('Informe um valor válido, como 50,90.');
 const [whole,fraction='']=clean.replace(',','.').split('.');
 const cents=Number(whole)*100+Number(fraction.padEnd(2,'0'));
 if(!Number.isSafeInteger(cents)||cents<1||cents>99999999999) throw new Error('Valor fora do limite.');
 return cents;
}
export function localDate(d=new Date()){return [d.getFullYear(),String(d.getMonth()+1).padStart(2,'0'),String(d.getDate()).padStart(2,'0')].join('-');}
export function monthBounds(month){const [y,m]=month.split('-').map(Number);return [month+'-01',String(y+(m===12?1:0))+'-'+String(m===12?1:m+1).padStart(2,'0')+'-01'];}
export function totals(rows){return rows.reduce((a,r)=>{const c=Number(r.amount_cents);a[r.kind]+=c;return a;},{income:0,expense:0});}

export function breakdown(rows){const categories=new Map();for(const r of rows){if(r.kind==='expense')categories.set(r.category,(categories.get(r.category)||0)+Number(r.amount_cents));}return [...categories].map(([category,cents])=>({category,cents})).sort((a,b)=>b.cents-a.cents||a.category.localeCompare(b.category));}
export function cashSummary(rows){const all=totals(rows),settled=totals(rows.filter(r=>r.status==='settled'));return {all,settled,projected:all.income-all.expense,realized:settled.income-settled.expense};}
