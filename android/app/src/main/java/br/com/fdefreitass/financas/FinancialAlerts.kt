package br.com.fdefreitass.financas

data class FinancialAlert(val id:String,val kind:String,val severity:String,val title:String,val date:String,val amount:Long,val items:Long)
data class AlertSnapshot(val total:Long,val alerts:List<FinancialAlert>)
fun alertTitle(kind:String)=when(kind){
 "overdue"->"Despesa atrasada"
 "due"->"Próximo vencimento"
 "card"->"Cartão: parcelas pendentes"
 "budget"->"Orçamento"
 "projection"->"Projeção negativa"
 else->"Aviso financeiro"
}
fun alertDetail(a:FinancialAlert)=when(a.kind){
 "budget"->"Limite: "+money(a.items)+" · "+if(a.amount>a.items)"Ultrapassado" else "A partir de 80%"
 "projection"->"Mês "+a.date.take(7)+" · déficit estimado"
 "card"->a.date.split("-").reversed().joinToString("/")+" · "+a.items+" lançamento(s) no intervalo de alerta"
 else->a.date.split("-").reversed().joinToString("/")
}
