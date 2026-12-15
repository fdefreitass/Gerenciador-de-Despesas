export const onboardingVersion=1;
export const onboardingKey=id=>'analista-onboarding-v'+onboardingVersion+':'+id;
export function onboardingSeen(storage,id){try{return storage.getItem(onboardingKey(id))==='done'}catch{return false}}
export function markOnboardingSeen(storage,id){try{storage.setItem(onboardingKey(id),'done');return true}catch{return false}}
export const tourSteps=[
 {icon:'home',label:'01 · SEU ESPAÇO',title:'Sua vida financeira, com clareza.',description:'Veja receitas, despesas e o resultado do mês em um só lugar. Escolha o mês que deseja acompanhar.',hint:'Visão geral',example:'Controle o que entra e o que sai.'},
 {icon:'wallet',label:'02 · ORGANIZE',title:'Cada conta no seu lugar.',description:'Cadastre suas contas e cartões, configure saldos iniciais e os dias de fechamento e vencimento.',hint:'Contas e cartões',example:'Acompanhe faturas sem duplicar despesas.'},
 {icon:'list',label:'03 · REGISTRE',title:'Pequenas escolhas, grandes resultados.',description:'Registre receitas, despesas e compras parceladas. Personalize categorias para entender seus hábitos.',hint:'Seu extrato',example:'Compras e parcelas com datas organizadas.'},
 {icon:'chart',label:'04 · EVOLUA',title:'Planeje o que vem pela frente.',description:'Crie orçamentos, metas e acompanhe seu patrimônio estimado. Você pode começar por qualquer área.',hint:'Seu planejamento',example:'Transforme objetivos em progresso.'}
];
