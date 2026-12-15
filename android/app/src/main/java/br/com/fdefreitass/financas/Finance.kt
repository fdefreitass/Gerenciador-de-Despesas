package br.com.fdefreitass.financas

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

data class Entry(val id:String, val kind:String, val description:String, val category:String, val cents:Long, val date:String, val status:String, val sourceId:String?,val seriesIndex:Int?=null,val seriesCount:Int?=null,val seriesMode:String?=null,val purchaseOn:String?=null,val subcategory:String?=null)
data class Source(val id:String, val name:String, val kind:String, val archived:Boolean,val closing:Int?=null,val due:Int?=null)
data class CardInvoice(val id:String,val name:String,val archived:Boolean,val limit:Long?,val closing:Int?,val due:Int?,val total:Long,val pending:Long,val settled:Long,val planned:Long)
data class MonthData(val entries:List<Entry>, val sources:List<Source>,val cards:List<CardInvoice> = emptyList())
data class Draft(val kind:String="expense", val description:String="", val amount:String="", val category:String="Alimentação", val date:String=LocalDate.now().toString(), val status:String="settled", val sourceId:String?=null, val id:String?=null,val autoCycle:Boolean=true,val requestId:String=java.util.UUID.randomUUID().toString(),val subcategory:String?=null,val purchaseOn:String?=null)
val categories = mapOf("expense" to listOf("Alimentação","Moradia","Transporte","Saúde","Lazer","Educação","Compras","Outros"),"income" to listOf("Salário","Freelance","Outros"))
fun parseCents(value:String):Long {
 val clean=value.trim()
 require(Regex("[0-9]{1,9}([,.][0-9]{1,2})?").matches(clean)) {"Informe um valor válido, como 50,90."}
 val cents=BigDecimal(clean.replace(',','.')).movePointRight(2).longValueExact()
 require(cents in 1L..99999999999L) {"Valor fora do limite."}
 return cents
}
fun money(cents:Long)=NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(BigDecimal.valueOf(cents,2))
fun monthBounds(month:YearMonth)=month.atDay(1).toString() to month.plusMonths(1).atDay(1).toString()
fun result(entries:List<Entry>, settledOnly:Boolean=false):Long=entries.filter{!settledOnly||it.status=="settled"}.sumOf{if(it.kind=="income") it.cents else -it.cents}
fun Entry.draft()=Draft(kind,description,BigDecimal.valueOf(cents,2).toPlainString().replace('.',','),category,date,status,sourceId,id,subcategory=subcategory,purchaseOn=purchaseOn)

data class SeriesDraft(val requestId:String=java.util.UUID.randomUUID().toString(),val mode:String="installment",val kind:String="expense",val description:String="",val amount:String="",val count:String="3",val category:String="Alimentação",val date:String=LocalDate.now().toString(),val sourceId:String?=null,val autoCycle:Boolean=true,val subcategory:String?=null)
fun seriesPreview(d:SeriesDraft):String {
 val n=d.count.toInt();require(n in 2..60)
 val cents=parseCents(d.amount)
 if(d.mode=="recurring")return money(cents*n)+" no período"
 require(cents>=n)
 val low=cents/n;val extra=cents%n
 return if(extra==0L) "$n × "+money(low) else "$extra × "+money(low+1)+" + "+(n-extra)+" × "+money(low)
}

data class ProjectionMonth(val month:LocalDate,val income:Long,val expense:Long,val realized:Long,val projected:Long,val cumulative:Long,val entries:Int)

data class Budget(val category:String,val limit:Long,val committed:Long,val realized:Long)
data class SavingsGoal(val id:String,val name:String,val target:Long,val saved:Long,val due:String?)
data class Planning(val budgets:List<Budget>,val goals:List<SavingsGoal>)

fun cardDue(purchase:LocalDate,closing:Int,due:Int,offset:Int=0):LocalDate {
 require(purchase.year in 1900..2100&&closing in 1..31&&due in 1..31&&offset in 0..59)
 var m=YearMonth.from(purchase)
 fun day(month:YearMonth,n:Int)=month.atDay(minOf(n,month.lengthOfMonth()))
 if(!purchase.isBefore(day(m,closing)))m=m.plusMonths(1)
 if(due<=closing||!day(m,due).isAfter(day(m,closing)))m=m.plusMonths(1)
 return day(m.plusMonths(offset.toLong()),due).also{require(it.year<=2100)}
}
fun Source.configuredCard()=kind=="credit_card"&&!archived&&closing!=null&&due!=null
fun cyclePreview(source:Source?,date:String,offset:Int=0):LocalDate?=runCatching {
 require(source!=null&&source.configuredCard())
 cardDue(LocalDate.parse(date),source!!.closing!!,source.due!!,offset)
}.getOrNull()

data class CustomCategory(val kind:String,val name:String,val archived:Boolean)
data class CustomSubcategory(val kind:String,val category:String,val name:String,val archived:Boolean)
data class CategoryCatalog(val categories:List<CustomCategory> = emptyList(),val subs:List<CustomSubcategory> = emptyList())
fun categoryNames(kind:String,catalog:CategoryCatalog,current:String="")=(categories.getValue(kind)+catalog.categories.filter{it.kind==kind&&!it.archived}.map{it.name}+listOf(current).filter{it.isNotBlank()}).distinct()
fun subNames(kind:String,category:String,catalog:CategoryCatalog,current:String?=null)=(catalog.subs.filter{it.kind==kind&&it.category==category&&!it.archived}.map{it.name}+listOfNotNull(current)).distinct()
