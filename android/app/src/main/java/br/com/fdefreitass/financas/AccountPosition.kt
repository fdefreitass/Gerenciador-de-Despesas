package br.com.fdefreitass.financas

data class AccountBalance(val id:String,val name:String,val archived:Boolean,val kind:String,val openingDate:String?,val openingCents:Long?,val balance:Long?)
data class AccountTransfer(val id:String,val fromName:String,val toName:String,val amount:Long,val date:String,val description:String)
data class AccountPosition(val date:String,val accounts:List<AccountBalance>,val total:Long,val configured:Int,val transfers:List<AccountTransfer>)
fun signedCents(value:String):Long {
 val v=value.trim()
 if(Regex("[+-]?0([,.]0{1,2})?").matches(v))return 0
 return if(v.startsWith("-"))-parseCents(v.substring(1)) else parseCents(v.removePrefix("+"))
}
