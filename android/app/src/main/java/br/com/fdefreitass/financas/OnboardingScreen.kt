package br.com.fdefreitass.financas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler

private data class TourStep(val icon:String,val label:String,val title:String,val description:String)
private val tourSteps=listOf(
 TourStep("home","SEU ESPAÇO","Sua vida financeira, com clareza.","Veja receitas, despesas e o resultado do mês em um só lugar. Escolha o mês que deseja acompanhar."),
 TourStep("wallet","ORGANIZE","Cada conta no seu lugar.","Cadastre contas e cartões, configure saldos iniciais, fechamento e vencimento."),
 TourStep("list","REGISTRE","Pequenas escolhas, grandes resultados.","Registre receitas, despesas e compras parceladas. Personalize categorias para entender seus hábitos."),
 TourStep("chart","EVOLUA","Planeje o que vem pela frente.","Crie orçamentos, metas e acompanhe seu patrimônio estimado. Comece por qualquer área.")
)
internal fun onboardingKey(userId:String)="onboarding_v1:"+userId

@Composable fun OnboardingScreen(onFinish:(Int)->Unit){
 var step by rememberSaveable{mutableIntStateOf(0)}
 val item=tourSteps[step]
 BackHandler{if(step>0)step-- else onFinish(0)}
 Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   AnalistaBrand()
   TextButton(onClick={onFinish(0)}){Text("Pular")}
  }
  Box(Modifier.fillMaxWidth().height(210.dp).background(Brush.linearGradient(listOf(Color(0xFF4D7EB8),Color(0xFF244777),Color(0xFF172E51))),RoundedCornerShape(26.dp)),contentAlignment=Alignment.Center){
   Box(Modifier.size(120.dp).background(Color.White.copy(alpha=.14f),RoundedCornerShape(32.dp)),contentAlignment=Alignment.Center){
    AnalistaIcon(item.icon,Modifier.size(64.dp),Color.White)
   }
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
   tourSteps.indices.forEach{i->Box(Modifier.weight(1f).height(5.dp).background(if(i<=step)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(8.dp)))}
  }
  Text("${step+1} DE ${tourSteps.size} · "+item.label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
  Text(item.title,style=MaterialTheme.typography.headlineLarge)
  Text(item.description,style=MaterialTheme.typography.bodyLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
  if(step<tourSteps.lastIndex){
   Button(onClick={step++},modifier=Modifier.fillMaxWidth()){Text("Continuar");Spacer(Modifier.width(8.dp));AnalistaIcon("arrow")}
  }else{
   Text("Por onde você quer começar?",style=MaterialTheme.typography.titleMedium)
   Button(onClick={onFinish(2)},modifier=Modifier.fillMaxWidth()){Text("Configurar contas e cartões")}
   OutlinedButton(onClick={onFinish(1)},modifier=Modifier.fillMaxWidth()){Text("Registrar movimentações")}
   OutlinedButton(onClick={onFinish(3)},modifier=Modifier.fillMaxWidth()){Text("Criar um planejamento")}
   TextButton(onClick={onFinish(0)},modifier=Modifier.fillMaxWidth()){Text("Ir para visão geral")}
  }
  if(step>0)TextButton(onClick={step--},modifier=Modifier.fillMaxWidth()){Text("Voltar")}
  Text("A introdução não cria lançamentos. Você pode revê-la na visão geral.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 }
}
