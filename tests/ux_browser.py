"""Audit the main navigation, document directory and reflow with a populated local home."""
import json
import os
from datetime import datetime
from pathlib import Path
from uuid import uuid4
from zoneinfo import ZoneInfo
from playwright.sync_api import expect, sync_playwright


def entry(kind, **fields):
    return {'id': str(uuid4()), 'kind': kind, 'data': fields}


room = entry('room', name='Buanderie')
task_name = 'Vérifier le filtre du sèche-linge'
due = datetime.now(ZoneInfo('Europe/Paris')).date().isoformat()
records = [
    room,
    entry('asset', name='Sèche-linge', room=room['id']),
    entry('asset', name='Lave-linge', room=room['id']),
    entry('task', name=task_name, day=due, cadence='Chaque mois', type='Professionnel'),
]
home = {'id': str(uuid4()), 'name': 'Appartement des Tilleuls', 'version': 1,
        'zone': 'Europe/Paris', 'inspections': [], 'archived': False,
        'book': {'version': 1, 'records': records}}
catalog = json.loads((Path(__file__).resolve().parents[1] / 'web/catalog/sections.json').read_text())

with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=os.getenv('CHROMIUM'), args=['--no-sandbox'])
    page = browser.new_page(viewport={'width': 390, 'height': 844}, locale='fr-FR', reduced_motion='reduce')
    page.set_default_timeout(5000)
    errors = []
    page.on('pageerror', lambda error: errors.append(str(error)))
    page.goto(os.environ['GUEST_URL'])
    page.evaluate('(h)=>localStorage.setItem("pepshome.properties.v1",JSON.stringify([h]))', home)
    page.reload()
    button = lambda name: page.get_by_role('button', name=name, exact=True)
    heading = lambda name: page.get_by_role('heading', name=name, exact=True)
    expect(heading(home['name'])).to_be_visible()

    page.keyboard.press('Tab')
    expect(page.get_by_role('link', name='Aller au contenu')).to_be_focused()
    page.keyboard.press('Enter')
    expect(page.get_by_role('main')).to_be_focused()
    page.keyboard.press('Tab')
    expect(button(task_name)).to_be_focused()
    page.keyboard.press('Enter')
    expect(button('Valider la réalisation')).to_be_visible()
    expect(button('Entretien')).to_have_attribute('aria-current', 'page')

    button('Inventaire').click()
    record = page.locator('summary').filter(has=heading('Sèche-linge'))
    expect(button('Modifier')).to_have_count(0)
    record.focus()
    page.keyboard.press('Space')
    expect(button('Modifier')).to_be_visible()
    button('Modifier').click()
    page.get_by_label('Nom de l’équipement').fill('Sèche-linge révisé')
    page.get_by_text('Informations complémentaires', exact=True).click()
    page.get_by_label('Numéro de série', exact=True).fill('UX-100-A')
    button('Enregistrer').click()
    expect(heading('Sèche-linge révisé')).to_be_visible()
    expect(page.locator('summary').filter(has=heading('Sèche-linge révisé'))).to_be_focused()
    expect(page.get_by_text('UX-100-A', exact=True)).to_be_visible()
    search = page.get_by_role('searchbox')
    search.fill('pompe')
    expect(heading('Aucun résultat')).to_be_visible()
    search.fill('')
    expect(heading('Lave-linge')).to_be_visible()

    button('Dossiers').click()
    groups = page.get_by_role('combobox', name='Rubrique', exact=True)
    for code, section in catalog.items():
        if section['area'] == 'Plus':
            button(section['label']).click()
            expect(groups).to_have_value(code)
            expect(groups).to_be_focused()
            expect(button('Ajouter · ' + section['singular'])).to_be_visible()

    for dest in ['Accueil','Énergie','Inventaire','Entretien','Dossiers','Paramètres']:
        button(dest).click()
        heading(home['name'] if dest == 'Accueil' else dest).wait_for()
        for width, font in [(390,100),(320,100),(320,200),(1280,200)]:
            page.set_viewport_size({'width':width,'height':844})
            page.evaluate("f=>document.documentElement.style.setProperty('font-size',f+'%','important')",font)
            assert page.evaluate('document.documentElement.scrollWidth <= innerWidth'), (dest, width, font)
            if dest == 'Accueil':
                box = button(task_name).bounding_box()
                print(f'Accueil {width}px · texte {font}% · échéance y={box["y"]:.0f}px', flush=True)
                if width == 390 and font == 100:
                    assert 0 <= box['y'] < 500 and box['y']+box['height'] < 844, box
        page.set_viewport_size({'width':390,'height':844})
        page.evaluate("document.documentElement.style.removeProperty('font-size')")
    assert not errors, errors
    browser.close()
    print('Navigation clavier, filtres, édition, huit dossiers et reflow vérifiés.')
