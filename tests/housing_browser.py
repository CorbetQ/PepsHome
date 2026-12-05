import os
from playwright.sync_api import expect, sync_playwright

with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=os.getenv('CHROMIUM'), args=['--no-sandbox'])
    page = browser.new_page(viewport={'width': 390, 'height': 844})
    page.goto(os.environ['GUEST_URL'])
    button = lambda name: page.get_by_role('button', name=name, exact=True)
    button('Paramètres').click()
    for name in ['Logement de départ', 'Logement d’arrivée']:
        button('Créer un logement').click()
        page.get_by_label('Nom du logement').fill(name)
        button('Enregistrer').click()
        page.get_by_role('combobox', name='Changer de logement').get_by_role('option',name=name).wait_for(state='attached')
    select = page.get_by_role('combobox', name='Changer de logement')
    select.select_option(label='Logement de départ')
    expect(select).to_be_focused()
    page.get_by_label('Lecture confort').check()
    page.reload()
    button('Paramètres').click()
    assert select.locator('option:checked').inner_text() == 'Logement de départ'
    assert page.get_by_label('Lecture confort').is_checked()
    button('Accueil').click()
    button('Comparer les logements').click()
    page.get_by_role('heading',name='Logement d’arrivée',exact=True).wait_for()
    button('Calendrier du logement').click()
    page.get_by_role('combobox',name='Période').select_option('month')
    button('Suivant').click()
    page.get_by_text('Aucune échéance sur cette période.').wait_for()
    browser.close()
    print('Création, changement de logement, persistance, comparaison et calendrier validés.')
