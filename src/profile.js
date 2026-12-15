export const avatarColors={blue:'#2B5C99',teal:'#287B73',violet:'#7255A6',slate:'#526784',amber:'#96601E',rose:'#A94D6D'};
export const blankProfile={display_name:'',avatar_color:'blue'};
export function initials(name){return name.trim().split(/\s+/).filter(Boolean).slice(0,2).map(s=>Array.from(s)[0].toLocaleUpperCase('pt-BR')).join('')||'MA'}
export function greeting(name){const first=name.trim().split(/\s+/)[0];return first?'Olá, '+first+'!':'Olá, boas-vindas.'}
