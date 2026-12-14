package br.com.fdefreitass.financas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable fun FinancialReportPanel(s:Session,month:YearMonth,revision:Int){
 val context=LocalContext.current
 val scope=rememberCoroutineScope()
 var annual by remember{mutableStateOf(false)}
 var retry by remember{mutableIntStateOf(0)}
 var report by remember(month,annual,revision,retry){mutableStateOf<FinancialReport?>(null)}
 var failure by remember(month,annual,revision,retry){mutableStateOf(false)}
 var snapshot by remember{mutableStateOf<FinancialReport?>(null)}
 var exporting by remember{mutableStateOf(false)}
 var message by remember{mutableStateOf("")}
 fun save(uri:android.net.Uri?,pdf:Boolean){
  val r=snapshot;snapshot=null
  if(uri==null||r==null){exporting=false;return}
  scope.launch{
   try{
    withContext(Dispatchers.IO){
     val stream=context.contentResolver.openOutputStream(uri,"w")?:error("Arquivo indisponível")
     stream.use{if(pdf)writeFinancialPdf(r,it) else it.write(financialReportCsv(r).toByteArray(Charsets.UTF_8))}
    }
    message="Relatório salvo no local escolhido."
   }catch(e:CancellationException){throw e}catch(_:Exception){message="Não foi possível salvar o arquivo."}finally{exporting=false}
  }
 }
 val csv=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){save(it,false)}
 val pdf=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){save(it,true)}
 LaunchedEffect(s.userId,month,annual,revision,retry){
  try{report=Api.report(s,month,if(annual)12 else 1)}catch(e:CancellationException){throw e}catch(_:Exception){failure=true}
 }
 Text("Relatórios financeiros",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
 Text("Apenas lançamentos cadastrados. Valores previstos e realizados não representam saldo bancário ou patrimônio.",style=MaterialTheme.typography.bodySmall)
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
  if(!annual)Button(onClick={},modifier=Modifier.weight(1f),enabled=false){Text("Mensal")} else OutlinedButton(onClick={annual=false},enabled=!exporting,modifier=Modifier.weight(1f)){Text("Mensal")}
  if(annual)Button(onClick={},modifier=Modifier.weight(1f),enabled=false){Text("Anual")} else OutlinedButton(onClick={annual=true},enabled=!exporting,modifier=Modifier.weight(1f)){Text("Anual")}
 }
 val r=report
 if(failure){Text("Não foi possível carregar o relatório.",color=MaterialTheme.colorScheme.error);TextButton(onClick={retry++}){Text("Tentar novamente")}}
 else if(r==null){LinearProgressIndicator(Modifier.fillMaxWidth())}
 else{
  Text(reportDate(r.start)+" a "+reportDate(r.endExclusive.minusDays(1)),fontWeight=FontWeight.SemiBold)
  Card(Modifier.fillMaxWidth()){
   Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
    Text("Receitas: "+money(r.income));Text("Despesas: "+money(r.expense))
    Text("Resultado previsto: "+money(r.result),fontWeight=FontWeight.Bold)
    Text("Resultado realizado: "+money(r.realized))
    Text("Comprometimento da renda: "+r.commitment);Text("Lançamentos: "+r.entries)
   }
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedButton(enabled=!exporting,onClick={snapshot=r;exporting=true;message="";try{csv.launch("relatorio-"+r.start.toString().take(7)+"-"+r.months.size+"m.csv")}catch(_:Exception){snapshot=null;exporting=false;message="Não foi possível abrir o seletor de arquivos."}},modifier=Modifier.weight(1f)){Text("CSV")}
   OutlinedButton(enabled=!exporting,onClick={snapshot=r;exporting=true;message="";try{pdf.launch("relatorio-"+r.start.toString().take(7)+"-"+r.months.size+"m.pdf")}catch(_:Exception){snapshot=null;exporting=false;message="Não foi possível abrir o seletor de arquivos."}},modifier=Modifier.weight(1f)){Text("PDF")}
  }
  if(exporting)LinearProgressIndicator(Modifier.fillMaxWidth())
  Text("Evolução mensal",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
  r.months.forEach{m->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
   Text(m.month.format(DateTimeFormatter.ofPattern("MM/yyyy")),fontWeight=FontWeight.SemiBold)
   if(m.entries==0)Text("Sem registros")
   Text("Receitas: "+money(m.income)+" · Despesas: "+money(m.expense))
   Text("Resultado: "+money(m.projected)+" · Realizado: "+money(m.realized))
  }}}
  Text("Comparativo por categoria",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
  Text("Período anterior de mesma duração, iniciado em "+reportDate(r.priorStart)+".",style=MaterialTheme.typography.bodySmall)
  if(r.categories.isEmpty())Text("Sem despesas nos períodos comparados.")
  r.categories.forEach{g->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
   Text(g.name,fontWeight=FontWeight.SemiBold);Text("Atual: "+money(g.current)+" · Realizado: "+money(g.settled))
   Text("Anterior: "+money(g.prior)+" · Diferença: "+money(g.current-g.prior))
  }}}
 }
 if(message.isNotBlank())Text(message)
}
