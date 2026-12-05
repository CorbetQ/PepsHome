import os
from playwright.sync_api import sync_playwright
from pathlib import Path
import json
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=os.getenv('CHROMIUM'), args=['--no-sandbox'])
 p=b.new_page(viewport={'width':390,'height':844});p.set_default_timeout(7000)
 errors=[];p.on('pageerror',lambda e: errors.append(str(e)))
 p.goto(os.getenv('GUEST_URL','http://localhost:8767'))
 def click(label):p.get_by_role('button',name=label,exact=True).click()
 def scan(name):
  p.add_script_tag(path=os.environ['AXE_JS'])
  found=p.evaluate("""async()=> (await axe.run(document,{runOnly:{type:'tag',values:['wcag2a','wcag2aa','wcag21aa','wcag22aa']}})).violations.map(v=>[v.id,v.nodes.map(n=>n.target)])""")
  print(name,found,flush=True)
  assert not found
 click('Ajouter un logement');p.get_by_label('Nom du logement').fill('Appartement');click('Enregistrer')
 p.get_by_role('heading',name='Appartement',exact=True).wait_for();scan('mobile/accueil')
 p.get_by_text('Pièces et fiche du logement',exact=True).click()
 p.get_by_role('combobox',name='Rubrique',exact=True).select_option('room');click('Ajouter · Pièce');p.get_by_label('Nom de la pièce').fill('Salon');click('Enregistrer')
 click('Inventaire');click('Ajouter · Équipement');p.get_by_label('Nom de l’équipement').fill('Fauteuil');p.get_by_role('combobox',name='Pièce',exact=True).select_option(label='Salon');click('Enregistrer')
 p.get_by_role('heading',name='Fauteuil').wait_for()
 click('Énergie');click('Ajouter · Compteur');p.get_by_label('Nom du compteur').fill('Eau');p.get_by_label('Énergie et unité').select_option('Eau · m³');click('Enregistrer')
 p.get_by_role('combobox',name='Rubrique',exact=True).select_option('reading');click('Ajouter · Relevé');p.get_by_role('combobox',name='Compteur',exact=True).select_option(label='Eau');p.get_by_role('textbox',name='Date du relevé',exact=True).fill('2026-03-20');p.get_by_role('textbox',name='Heure locale',exact=True).fill('09:30');p.get_by_label('Index cumulé').fill('100');click('Enregistrer')
 click('Entretien');click('Ajouter · Tâche');p.get_by_label('Tâche à effectuer').fill('Filtre');p.get_by_label('Échéance',exact=True).fill('2026-03-31');p.get_by_label('Récurrence').select_option('Chaque mois');p.get_by_role('combobox',name='Intervention',exact=True).select_option('Professionnel');click('Enregistrer');p.get_by_text('Filtre',exact=True).click();click('Valider la réalisation');p.get_by_text('2026-04-30',exact=True).wait_for()
 click('Paramètres');p.get_by_label('Apparence').select_option('Sombre');p.get_by_label('Couleur d’accent').select_option('Encre');scan('mobile/paramètres sombres')
 click('Dossiers');scan('dossiers groupés');click('Ajouter · Document');p.get_by_label('Titre',exact=True).fill('Bail');p.get_by_label('Classement').select_option('Bail');click('Enregistrer');p.locator('summary').filter(has=p.get_by_role('heading',name='Bail',exact=True)).click();click('Consulter la pièce jointe')
 p.get_by_label('Joindre un fichier').set_input_files({'name':'test.pdf','mimeType':'application/pdf','buffer':b'%PDF-test'})
 p.get_by_role('button',name='Consulter la pièce jointe').wait_for();click('Consulter la pièce jointe');p.get_by_role('button',name='Exporter la version 1').wait_for()
 p.reload();click('Inventaire');p.get_by_role('heading',name='Fauteuil').wait_for();p.set_viewport_size({'width':1280,'height':900});click('Accueil');scan('desktop/accueil sombre')
 p.emulate_media(reduced_motion='reduce')
 for shortcut,area,section in [('Mes compteurs','Énergie','meter'),('Mes équipements','Inventaire','asset'),('Mon entretien','Entretien','task')]:
  click_shortcut=p.get_by_role('button',name=shortcut)
  click_shortcut.click()
  assert p.get_by_role('combobox',name='Rubrique',exact=True).input_value()==section
  assert p.get_by_role('navigation',name='Rubriques').locator('[aria-current]').inner_text()==area
  assert p.locator('#detail').evaluate('e=>document.activeElement===e')
  assert p.locator('.hero').evaluate('e=>getComputedStyle(e).animationName')=='none'
  scan(area)
  click('Accueil')
 for width in [320,390,768,1280]:
  p.set_viewport_size({'width':width,'height':844})
  assert p.evaluate('document.documentElement.scrollWidth <= innerWidth'),width
 p.get_by_label('Changer de logement · Appartement',exact=True).click()
 click('Ajouter un logement')
 p.get_by_role('textbox',name='Fin de contrat',exact=True).fill('2028-02-01')
 p.get_by_role('button',name='Calendrier · Fin de contrat').click()
 p.set_viewport_size({'width':320,'height':750})
 p.evaluate("document.documentElement.style.setProperty('font-size','200%','important')")
 calendar=p.get_by_role('dialog',name='Fin de contrat',exact=True)
 assert calendar.evaluate('e=>e.scrollWidth<=e.clientWidth')
 scan('calendrier à texte agrandi')
 click('mardi 29 février 2028')
 click('Choisir')
 p.evaluate("document.documentElement.style.removeProperty('font-size')")
 p.set_viewport_size({'width':390,'height':844})
 assert p.get_by_role('textbox',name='Fin de contrat',exact=True).input_value()=='2028-02-29'
 scan('formulaire de logement')
 click('Annuler')
 p.get_by_text('Déménagement et rendez-vous',exact=True).click()
 p.get_by_text('Gérer ce logement',exact=True).click()
 click('Archiver')
 scan('confirmation')
 safe=p.get_by_role('dialog').get_by_role('button',name='Annuler')
 assert safe.evaluate('e=>document.activeElement===e')
 p.keyboard.press('Escape')
 assert not p.get_by_role('dialog').count()
 assert not errors,errors
 print('Parcours persistants et accessibilité automatisée OK.')
