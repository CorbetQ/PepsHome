"""Exercise the actual read-only member journey against a local PepsGoal backend."""
import os
from datetime import date, timedelta
from urllib.parse import urlparse
from uuid import uuid4
from playwright.sync_api import expect, sync_playwright

base = os.environ['API_URL']
assert urlparse(base).hostname in ['localhost', '127.0.0.1']
password = 'temporary-reader-test-password'

with sync_playwright() as pw:
    api = pw.request.new_context(base_url=base)

    def call(method, path, status, token=None, data=None):
        headers = {'authorization': 'Bearer ' + token} if token else {}
        res = api.fetch(path, method=method, headers=headers, data=data)
        assert res.status == status, (method, path, res.status, res.text())
        return res.json() if status != 204 else None

    def account():
        user = 'ux' + uuid4().hex[:12]
        result = call('POST', '/v1/auth/register', 201, data={'username':user,'displayName':'Test UX','password':password,'acceptTerms':True})
        return user, result['accessToken']

    _, owner = account()
    reader_name, reader = account()
    prop = '/v1/home/properties/' + str(uuid4())
    call('PUT', prop, 201, owner, {'version':0,'name':'Maison partagée','zone':'Europe/Paris',
        'contractEnd':str(date.today()+timedelta(days=1)),'inspections':[]})
    records = [{'kind':'asset','id':str(uuid4()),'data':{'name':'Fauteuil bleu','model':'Modèle Alba'}}]
    call('PUT', prop + '/book', 200, owner, {'version':0,'records':records})
    share = call('POST', prop+'/members', 201, owner, {'username':reader_name,'role':'reader'})['id']
    call('POST', '/v1/home/shares/'+share+'/accept', 200, reader)
    call('PUT', prop+'/book?share='+share, 403, reader, {'version':1,'records':[]})

    browser = pw.chromium.launch(executable_path=os.getenv('CHROMIUM'), args=['--no-sandbox'])
    p = browser.new_page(viewport={'width':390,'height':844}, locale='fr-FR')
    p.goto(os.environ['HOME_WEB_URL'])
    button = lambda name:p.get_by_role('button',name=name,exact=True)
    button('Connexion PepsGoal').click()
    p.get_by_label('Identifiant',exact=True).fill(reader_name)
    p.get_by_label('Mot de passe').fill(password)
    button('Se connecter').click()
    expect(p.get_by_role('heading',name='Maison partagée',exact=True)).to_be_visible()
    button('Fin du contrat').click()
    expect(p.get_by_role('dialog', name='Fin du contrat')).to_be_visible()
    button('Fermer').click()
    expect(button('Fin du contrat')).to_be_focused()
    button('Inventaire').click()
    p.locator('summary').filter(has_text='Fauteuil bleu').click()
    expect(p.get_by_text('Modèle Alba', exact=True)).to_be_visible()
    for name in ['Ajouter · Équipement','Modifier','Supprimer','Ajouter une réparation']:
        expect(button(name)).to_have_count(0)
    browser.close()
    print('Partage accepté, consultation du contrat et de l’équipement, commandes d’écriture absentes et mutation API refusée.')
