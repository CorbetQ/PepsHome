import test from 'node:test';
import assert from 'node:assert/strict';
import {budget,deadlines,explainBill,gaps,lookupAll} from '../web/notebook.js';
import {completeTask} from '../web/domain.js';

const row=(kind,data)=>({kind,id:crypto.randomUUID(),data});

test('Les frais et le dépôt récupérable restent distincts à chaque étape',()=>{
  const cost=(amount,stage,category)=>row('moveCost',{amount,stage,category});
  const result=budget([cost('12.10','Payé','Cartons'),cost('110','Payé','Dépôt de garantie'),cost('30','Engagé','Transport')]);
  assert.match(result[2],/12,10.*110,00/);
  assert.match(result[1],/30,00.*0,00/);
});

test('Le calendrier respecte le fuseau et retire la tâche déjà réalisée',()=>{
  const task=row('task',{name:'Clés',day:'2026-03-03'});
  const completed=completeTask([task],task,'2026-03-03','Moi');
  assert.equal(completeTask(completed,task,'2026-03-04','Autre'),completed);
  assert.equal(completed[1].data.actor,'Moi');
  const home={zone:'Europe/Paris',contractEnd:'2026-04-30',inspections:[{at:'2026-03-15T23:30:00Z'}]};
  assert.deepEqual(deadlines(home,completed).map(x=>x.day),['2026-03-16','2026-04-30']);
});

test('Une recherche de pièce retrouve son équipement et sa facture',()=>{
  const room=row('room',{name:'Cuisine'}),asset=row('asset',{name:'Four',room:room.id});
  const invoice=row('document',{name:'Ticket',asset:asset.id});
  assert.deepEqual(lookupAll([room,asset,invoice],'cuisine'),[room,asset,invoice]);
  assert.equal(gaps(asset).length,3);
});

test('La décomposition de la facture explique la durée et les variations de prix',()=>{
  const bill=data=>row('bill',{type:'Facture',status:'Confirmée',meter:'eau',...data});
  const a=bill({name:'Mars',day:'2026-03-31',start:'2026-03-01',end:'2026-03-30',quantity:'30',rate:'2',fixed:'10',amount:'70'});
  const b=bill({name:'Avril',day:'2026-04-30',start:'2026-04-01',end:'2026-04-30',quantity:'32',rate:'3',fixed:'12',amount:'108'});
  const detail=explainBill(b,[a,b]).join('\n');
  assert.match(detail,/38,00/);assert.match(detail,/Consommation hors durée · 4,00/);
  assert.match(detail,/Tarif unitaire · 32,00/);assert.match(detail,/Part non attribuée · 0,00/);
});
