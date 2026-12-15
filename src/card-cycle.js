// Gregorian calendar in UTC; no local timezone shifts. Closing day starts next cycle.
export function cardDue(purchase,closing,due,offset=0){
 if(!/^\d{4}-\d{2}-\d{2}$/.test(purchase)||!Number.isInteger(closing)||closing<1||closing>31||!Number.isInteger(due)||due<1||due>31||!Number.isInteger(offset)||offset<0||offset>59)return null;
 const [y,m,d]=purchase.split('-').map(Number);
 if(y<1900||y>2100||m<1||m>12||d<1||d>new Date(Date.UTC(y,m,0)).getUTCDate())return null;
 const day=(month,n)=>Math.min(n,new Date(Date.UTC(y,month+1,0)).getUTCDate());
 let month=m-1;
 if(d>=day(month,closing))month++;
 if(due<=closing||day(month,due)<=day(month,closing))month++;
 month+=offset;
 const result=new Date(Date.UTC(y,month,day(month,due))).toISOString().slice(0,10);
 return result<='2100-12-31'?result:null;
}
export function cardCycle(source,date){
 if(!source||source.kind!=='credit_card'||source.archived)return null;
 return cardDue(date,source.closing_day,source.due_day);
}
