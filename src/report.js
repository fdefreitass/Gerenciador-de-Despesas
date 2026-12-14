// CSV summary, semicolon separated, decimal comma; neutralize spreadsheet formulas in labels.
export function csvCell(value){
 let s=String(value??'');
 if(/^[\s\u0000-\u001f]*[=+\-@]/u.test(s)||/^[\t\r\n]/.test(s))s="'"+s;
 return '"'+s.replace(/"/g,'""')+'"';
}
const decimal=c=>(Number(c)/100).toFixed(2).replace('.',',');
export function reportCsv(r){
 const lines=[['Relatório financeiro',r.start,r.end_exclusive,'Fim exclusivo'].map(csvCell).join(';'),
 ['Mês','Receitas (R$)','Despesas (R$)','Resultado (R$)','Realizado (R$)'].map(csvCell).join(';'),
 ...r.months.map(m=>[csvCell(m.month),decimal(m.income),decimal(m.expense),decimal(m.projected),decimal(m.realized)].join(';')),
 '',
 ['Categoria','Despesas (R$)','Realizado (R$)','Período anterior (R$)'].map(csvCell).join(';'),
 ...r.categories.map(c=>[csvCell(c.category),decimal(c.current_cents),decimal(c.settled_cents),decimal(c.prior_cents)].join(';'))];
 return '\uFEFF'+lines.join('\r\n')+'\r\n';
}
