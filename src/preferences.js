export const themes=['light','dark','system'];
export const startTabs=['home','entries','accounts','planning','reports'];
export const alertDays=[3,7,15];
export const defaults={hideHome:false,startTab:'home',alertDays:7};
export function normalizePrefs(value){const v=value||{};return {hideHome:v.hideHome===true,startTab:startTabs.includes(v.startTab)?v.startTab:'home',alertDays:alertDays.includes(v.alertDays)?v.alertDays:7}}
export const prefsKey=id=>'analista-preferences-v1:'+id;
export function readPrefs(storage,id){try{return normalizePrefs(JSON.parse(storage.getItem(prefsKey(id))||'{}'))}catch{return {...defaults}}}
export function writePrefs(storage,id,value){try{storage.setItem(prefsKey(id),JSON.stringify(normalizePrefs(value)));return true}catch{return false}}
export function readTheme(storage){try{const v=storage.getItem('analista-theme');return themes.includes(v)?v:'system'}catch{return 'system'}}
export function writeTheme(storage,value){try{storage.setItem('analista-theme',themes.includes(value)?value:'system');return true}catch{return false}}
export function resolvedDark(theme,systemDark){return theme==='dark'||(theme==='system'&&systemDark)}
