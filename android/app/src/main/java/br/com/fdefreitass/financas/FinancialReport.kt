package br.com.fdefreitass.financas

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ReportCategory(val name:String,val current:Long,val settled:Long,val prior:Long)
data class FinancialReport(val start:LocalDate,val endExclusive:LocalDate,val priorStart:LocalDate,val months:List<ProjectionMonth>,val categories:List<ReportCategory>,val income:Long,val expense:Long,val settledIncome:Long,val settledExpense:Long,val entries:Long){
 val result get()=income-expense
 val realized get()=settledIncome-settledExpense
 val commitment get()=if(income>0)String.format(Locale.forLanguageTag("pt-BR"),"%.1f%%",expense.toDouble()/income*100) else "Sem receita registrada"
}
fun reportDate(date:LocalDate)=date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
fun csvCell(value:String):String {
 val clean=if(value.trimStart().firstOrNull() in listOf('=','+','-','@')||value.firstOrNull() in listOf('\t','\r','\n')) "'"+value else value
 return "\""+clean.replace("\"","\"\"")+"\""
}
private fun decimal(cents:Long)=BigDecimal.valueOf(cents,2).toPlainString().replace('.',',')
fun financialReportCsv(r:FinancialReport):String {
 val rows=mutableListOf<String>()
 rows+=listOf("Relatório financeiro",r.start.toString(),r.endExclusive.toString(),"Fim exclusivo").joinToString(";"){csvCell(it)}
 rows+=listOf("Mês","Receitas (R$)","Despesas (R$)","Resultado (R$)","Realizado (R$)").joinToString(";"){csvCell(it)}
 r.months.forEach{m->rows+=listOf(csvCell(m.month.toString()),decimal(m.income),decimal(m.expense),decimal(m.projected),decimal(m.realized)).joinToString(";")}
 rows+=""
 rows+=listOf("Categoria","Despesas (R$)","Realizado (R$)","Período anterior (R$)").joinToString(";"){csvCell(it)}
 r.categories.forEach{g->rows+=listOf(csvCell(g.name),decimal(g.current),decimal(g.settled),decimal(g.prior)).joinToString(";")}
 return "\uFEFF"+rows.joinToString("\r\n")+"\r\n"
}
fun writeFinancialPdf(r:FinancialReport,out:OutputStream){
 val doc=PdfDocument()
 val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK;textSize=11f}
 var page:PdfDocument.Page?=null
 var pageNumber=0
 var y=0f
 fun finishPage(){
  page?.let{p->paint.typeface=Typeface.DEFAULT;paint.textSize=9f;p.canvas.drawText("Minhas finanças • Alpha 0.8     |     Página "+pageNumber,42f,809f,paint);doc.finishPage(p)}
  page=null
 }
 fun newPage(){
  finishPage();pageNumber++
  page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,pageNumber).create())
  y=52f
  paint.typeface=Typeface.DEFAULT_BOLD;paint.textSize=16f
  page!!.canvas.drawText("Relatório financeiro",42f,y,paint);y+=27f
 }
 fun line(text:String,bold:Boolean=false,size:Float=11f){
  val clean=text.replace(Regex("[\\r\\n\\t]+")," ")
  var remaining=clean
  do {
   if(page==null||y+size+7>780f)newPage()
   paint.typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT
   paint.textSize=size
   val count=paint.breakText(remaining,true,511f,null).coerceAtLeast(1).coerceAtMost(remaining.length)
   val part=remaining.take(count)
   page!!.canvas.drawText(part,42f,y,paint);y+=size+6
   remaining=remaining.drop(count)
  }while(remaining.isNotEmpty())
 }
 try{
  newPage()
  line("Período: "+reportDate(r.start)+" a "+reportDate(r.endExclusive.minusDays(1)),true)
  line("Valores cadastrados, previstos e realizados. Não representam saldo bancário.")
  line("Receitas: "+money(r.income)+"   |   Despesas: "+money(r.expense))
  line("Resultado previsto: "+money(r.result)+"   |   Realizado: "+money(r.realized),true)
  line("Comprometimento: "+r.commitment+"   |   Lançamentos: "+r.entries)
  y+=12f;line("Evolução mensal",true,14f)
  r.months.forEach{m->
   if(y>735f)newPage()
   line(m.month.format(DateTimeFormatter.ofPattern("MM/yyyy"))+(if(m.entries==0)" • sem registros" else ""),true)
   line("Receitas: "+money(m.income)+" | Despesas: "+money(m.expense))
   line("Resultado: "+money(m.projected)+" | Realizado: "+money(m.realized))
  }
  y+=12f;line("Comparativo por categoria",true,14f)
  line("Período anterior iniciado em "+reportDate(r.priorStart)+".")
  if(r.categories.isEmpty())line("Sem despesas nos períodos comparados.")
  r.categories.forEach{g->
   if(y>735f)newPage()
   line(g.name,true)
   line("Atual: "+money(g.current)+" | Realizado: "+money(g.settled))
   line("Anterior: "+money(g.prior)+" | Diferença: "+money(g.current-g.prior))
  }
  finishPage();doc.writeTo(out)
 }finally{if(page!=null)finishPage();doc.close()}
}
