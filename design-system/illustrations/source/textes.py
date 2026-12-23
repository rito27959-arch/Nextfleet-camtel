"""Titres, phrases d'aide et actions (français). {variables} à remplacer par l'app."""

TEXTES = {
    "hors-ligne": {
        "titre": "Pas de réseau ici",
        "texte": "Vos saisies sont gardées sur le téléphone et partiront toutes seules au retour du réseau. Vous pouvez continuer votre travail.",
        "texte_bureau": "Pas de connexion depuis {heure}. Vous voyez les dernières données reçues ; tout se remet à jour dès le retour du réseau.",
        "action": {"libelle": "Réessayer", "role": "principale"},
        "action_secondaire": None,
    },
    "serveur-injoignable": {
        "titre": "Le serveur ne répond pas",
        "texte": "Votre téléphone fonctionne : c'est le serveur NexFleet qui ne répond pas. Vos saisies restent sur l'appareil et nous réessayons automatiquement.",
        "texte_bureau": "Le serveur NexFleet ne répond pas. Les données affichées sont les dernières reçues ({heure}) et nous réessayons automatiquement.",
        "action": {"libelle": "Réessayer", "role": "principale"},
        "action_secondaire": None,
    },
    "synchro-en-attente": {
        "titre": "{n} saisies en attente d'envoi",
        "texte": "Elles sont bien enregistrées sur ce téléphone et partiront automatiquement dès que le réseau sera stable. Ne désinstallez pas l'application d'ici là.",
        "texte_bureau": "{n} modifications sont enregistrées sur ce poste et seront envoyées dès que le serveur répondra. Ne fermez pas votre session d'ici là.",
        "action": {"libelle": "Envoyer maintenant", "role": "principale"},
        "action_secondaire": {"libelle": "Voir le détail", "role": "texte"},
    },
    "liste-vide": {
        "titre": "Aucune mission aujourd'hui",
        "texte": "Rien n'est prévu pour vous ce {jour}. Si l'on vous a confié une mission, demandez à votre gestionnaire de l'enregistrer dans NexFleet.",
        "texte_bureau": "Aucune mission n'est planifiée ce {jour}. Les réservations validées apparaîtront ici.",
        "action": {"libelle": "Voir les prochains jours", "role": "principale"},
        "action_secondaire": None,
    },
    "aucun-message": {
        "titre": "Pas encore de message",
        "texte": "Les échanges avec votre gestionnaire et le parc apparaîtront ici, rangés par mission.",
        "texte_bureau": "Les échanges avec les conducteurs apparaîtront ici, rangés par mission.",
        "action": {"libelle": "Écrire au gestionnaire", "role": "principale"},
        "texte_action_bureau": "Nouveau message",
        "action_secondaire": None,
    },
    "recherche-vide": {
        "titre": "Aucun résultat pour « {requete} »",
        "texte": "Vérifiez l'orthographe, ou cherchez par plaque (CE 7302 RT), par ville ou par numéro de mission.",
        "texte_bureau": "Vérifiez l'orthographe, ou cherchez par plaque, ville, conducteur ou numéro de mission. Les filtres actifs peuvent aussi masquer des résultats.",
        "action": {"libelle": "Effacer la recherche", "role": "principale"},
        "action_secondaire": None,
    },
    "erreur-inattendue": {
        "titre": "Un imprévu de notre côté",
        "texte": "Quelque chose s'est mal passé dans l'application. Vos données ne sont pas perdues. Réessayez ; si cela recommence, signalez-le avec le code {code}.",
        "texte_bureau": "Quelque chose s'est mal passé. Vos données ne sont pas perdues. Réessayez ; si cela recommence, signalez-le avec le code {code}.",
        "action": {"libelle": "Réessayer", "role": "principale"},
        "action_secondaire": {"libelle": "Signaler le problème", "role": "texte"},
    },
    "acces-refuse": {
        "titre": "Cette page ne vous est pas ouverte",
        "texte": "Votre profil ({role}) ne donne pas accès à cette page. Si vous en avez besoin pour votre travail, demandez l'accès à votre responsable de parc.",
        "texte_bureau": "Votre profil ({role}) ne donne pas accès à cette page. Un administrateur peut vous l'ouvrir depuis « Comptes ».",
        "action": {"libelle": "Retour à l'accueil", "role": "principale"},
        "action_secondaire": {"libelle": "Demander l'accès", "role": "texte"},
    },
}

EXEMPLES = {"heure": "16:40", "n": "3", "jour": "mardi", "requete": "CE 7320", "code": "E-4021", "role": "Conducteur"}


def _typo(s):
    """Typographie française : espace fine insécable avant ; : ! ? et insécable dans les guillemets et les plaques."""
    import re
    if not isinstance(s, str):
        return s
    s = s.replace("'", "\u2019")
    s = re.sub(r" ([;:!?])", "\u202f\\1", s)
    s = s.replace("« ", "«\u00a0").replace(" »", "\u00a0»")
    s = re.sub(r"\b([A-Z]{2}) (\d{4}) ([A-Z]{2})\b", "\\1\u00a0\\2\u00a0\\3", s)
    return s


def _appliquer(d):
    if isinstance(d, dict):
        return {k: _appliquer(v) for k, v in d.items()}
    return _typo(d)


TEXTES = _appliquer(TEXTES)
