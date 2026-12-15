package br.com.fdefreitass.financas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

data class LinkedPayment(val id:String,val account:String,val card:String,val amount:Long,val date:String,val month:String,val voided:Boolean)

@Composable fun LinkedInvoiceDialog(s:Session,card:CardInvoice,month:YearMonth,onClose:()->Unit,onPaid:()->Unit){
 val scope=rememberCoroutineScope()
 var accounts by remember{mutableStateOf<List<AccountBalance>>(emptyList())}
 var loading by remember{mutableStateOf(true)}
 var account by remember{mutableStateOf("")}
 var amount by remember{mutableStateOf(java.math.BigDecimal.valueOf(card.pending,2).toPlainString().replace('.',','))}
 var date by remember{mutableStateOf(LocalDate.now().toString())}
 var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf("")}
 var key by remember{mutableStateOf<String?>(null)}
 var confirmClose by remember{mutableStateOf(false)}
 var expanded by remember{mutableStateOf(false)}
 LaunchedEffect(s.userId){try{accounts=Api.accountPosition(s,LocalDate.now().toString()).accounts.filter{!it.archived&&it.openingDate!=null}}catch(e:CancellationException){throw e}catch(e:Exception){error="Não foi possível consultar as contas."}finally{loading=false}}
 fun close(){if(!busy){if(key!=null)confirmClose=true else onClose()}}
 AlertDialog(onDismissRequest={close()},title={Text("Registrar pagamento")},text={
  Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
   Text(card.name+" · "+month)
   Text(money(card.pending),style=MaterialTheme.typography.headlineMedium)
   Text("Informe o valor integral ou parcial já pago. A conta escolhida terá o saldo reduzido, sem criar outra despesa.")
   OutlinedTextField(amount,{amount=it},label={Text("Valor pago (R$)")},enabled=!busy&&key==null,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth())
   TextButton(onClick={amount=java.math.BigDecimal.valueOf(card.pending,2).toPlainString().replace('.',',')},enabled=!busy&&key==null){Text("Usar valor integral")}
   if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
   if(!loading&&accounts.isEmpty())Text("Configure o saldo inicial de uma conta em Saldos e transferências.")
   Box{
    OutlinedButton(onClick={expanded=true},enabled=!busy&&key==null&&!loading&&accounts.isNotEmpty(),modifier=Modifier.fillMaxWidth()){Text(accounts.find{it.id==account}?.name?:"Conta de origem")}
    DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){accounts.forEach{a->DropdownMenuItem(text={Text(a.name)},onClick={account=a.id;expanded=false})}}
   }
   OutlinedTextField(date,{date=it},label={Text("Data (AAAA-MM-DD)")},enabled=!busy&&key==null,singleLine=true,modifier=Modifier.fillMaxWidth())
   if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
  }
 },confirmButton={TextButton(enabled=!busy&&!loading&&account.isNotBlank(),onClick={
  val paid=runCatching{LocalDate.parse(date)}.getOrNull()
  val cents=runCatching{parseCents(amount)}.getOrNull()
  val opening=accounts.find{it.id==account}?.openingDate?.let{LocalDate.parse(it)}
  if(paid==null||opening==null||paid<opening||paid>LocalDate.now()){error="Confira a data-base da conta e a data do pagamento."}
  else if(cents==null||cents<=0||cents>card.pending){error="Informe um valor válido até o saldo em aberto."}
  else scope.launch{
   busy=true;error=""
   val id=key?:UUID.randomUUID().toString().also{key=it}
   try{Api.payLinkedInvoice(s,id,card.id,account,month,date,card.pending,cents);onPaid()}catch(e:CancellationException){throw e}catch(e:Exception){error="Não foi possível confirmar. Tente novamente com a mesma chave ou confira o histórico."}finally{busy=false}
  }
 }){Text(if(key==null)"Confirmar" else "Tentar novamente")}},dismissButton={TextButton(enabled=!busy,onClick={close()}){Text("Fechar")}})
 if(confirmClose)AlertDialog(onDismissRequest={confirmClose=false},title={Text("Conferir pagamento")},text={Text("Confira o histórico antes de iniciar outro pagamento.")},confirmButton={TextButton(onClick=onClose){Text("Fechar e atualizar")}},dismissButton={TextButton(onClick={confirmClose=false}){Text("Voltar")}})
}

@Composable fun LinkedPaymentHistory(s:Session,revision:Int,onChanged:()->Unit){
 val scope=rememberCoroutineScope()
 var rows by remember{mutableStateOf<List<LinkedPayment>>(emptyList())}
 var error by remember{mutableStateOf(false)}
 var loading by remember{mutableStateOf(true)}
 var busy by remember{mutableStateOf(false)}
 var selected by remember{mutableStateOf<LinkedPayment?>(null)}
 var message by remember{mutableStateOf("")}
 LaunchedEffect(s.userId,revision){loading=true;error=false;try{rows=Api.linkedPayments(s,LocalDate.now().toString())}catch(e:CancellationException){throw e}catch(e:Exception){error=true}finally{loading=false}}
 Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
   Text("Pagamentos de faturas",style=MaterialTheme.typography.titleLarge)
   Text("Até 100 pagamentos vinculados, inclusive cancelados. Cancelar corrige o registro na data original; não é um estorno bancário.",style=MaterialTheme.typography.bodySmall)
   when{loading->LinearProgressIndicator(Modifier.fillMaxWidth());error->Text("Falha ao carregar. Atualize a tela.");rows.isEmpty()->Text("Nenhum pagamento vinculado.");else->rows.forEach{p->
    Text(p.account+" → "+p.card)
    Text(money(p.amount)+" · "+p.date+" · Fatura "+p.month.take(7),style=MaterialTheme.typography.bodySmall)
    if(p.voided)Text("Registro cancelado",style=MaterialTheme.typography.bodySmall) else TextButton(enabled=!busy,onClick={selected=p;message=""}){Text("Cancelar registro")}
    HorizontalDivider()
   }}
  }
 }
 selected?.let{p->AlertDialog(onDismissRequest={if(!busy)selected=null},title={Text("Cancelar registro incorreto?")},text={Column{Text("O saldo original será recalculado em "+money(p.amount)+" e a parte paga será reaberta. Isso não movimenta dinheiro no banco.");if(message.isNotBlank())Text(message,color=MaterialTheme.colorScheme.error)}},confirmButton={TextButton(enabled=!busy,onClick={scope.launch{busy=true;message="";try{Api.voidLinkedPayment(s,p.id);selected=null;onChanged()}catch(e:CancellationException){throw e}catch(e:Exception){message="Não foi possível confirmar. Tente novamente ou atualize."}finally{busy=false}}}){Text("Confirmar cancelamento")}},dismissButton={TextButton(enabled=!busy,onClick={selected=null}){Text("Voltar")}})}
}
