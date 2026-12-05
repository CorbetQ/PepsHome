import os
from playwright.sync_api import sync_playwright
from uuid import uuid4
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=os.getenv('CHROMIUM'), args=['--no-sandbox'])
 user='b'+uuid4().hex[:12];password='temporary-local-testing';reg=pw.request.new_context().post(os.environ['API_URL']+'/v1/auth/register',data={'username':user,'displayName':'Test PepsHome','password':password,'acceptTerms':True});assert reg.status==201
 for i in [1,2]:
  ctx=b.new_context();p=ctx.new_page();p.set_default_timeout(10000);p.goto(os.environ['HOME_WEB_URL'])
  def click(label):p.get_by_role('button',name=label,exact=True).click()
  click('Connexion PepsGoal');p.get_by_label('Identifiant',exact=True).fill(user);p.get_by_label('Mot de passe').fill(password);click('Se connecter');p.get_by_role('button',name='Déconnexion').wait_for()
  assert all(c['httpOnly'] and c['secure'] for c in ctx.cookies() if c['name'].startswith('ph_'))
  if i==1:
   click('Ajouter un logement');p.get_by_label('Nom du logement').fill('Résidence');click('Enregistrer');p.get_by_text('Vue du logement').count()
   click('Inventaire');click('Ajouter · Équipement');p.get_by_label('Nom de l’équipement').fill('Lampe');click('Enregistrer');p.get_by_role('heading',name='Lampe').wait_for()
   ctx.set_offline(True)
   click('Ajouter · Équipement');p.get_by_label('Nom de l’équipement').fill('Chaise hors ligne');click('Enregistrer');p.get_by_role('heading',name='Chaise hors ligne').wait_for();p.get_by_text('Modifications en attente').wait_for()
   ctx.set_offline(False);p.get_by_text('Modifications en attente').wait_for(state='hidden')
  else:
   click('Inventaire');p.get_by_role('heading',name='Chaise hors ligne').wait_for()
   p.reload();click('Inventaire');p.get_by_role('heading',name='Lampe').wait_for()
  click('Paramètres');p.get_by_role('link',name='Ouvrir mon tableau Peps Suite').click()
  p.get_by_role('heading',name='Mon tableau Peps Suite').wait_for()
  p.get_by_text('PepsHome · Disponible',exact=True).wait_for()
  p.get_by_role('link',name='Ouvrir PepsHome').click()
  click('Déconnexion');p.get_by_text('Aucun logement enregistré').wait_for();ctx.close()
 print('Connexion HttpOnly, mutation hors ligne, reprise et lecture sur un second appareil : OK')
