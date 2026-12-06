# Prospect Manager (Android)

Application Android privée, hors ligne et en français pour gérer un business Longrich : filleuls & prospects, ventes avec confirmation manuelle des commissions/cashback, portefeuille et retraits, relances WhatsApp et administration protégée par mot de passe.

## 1. Envoyer le projet sur GitHub depuis Google AI Studio

Google AI Studio ne crée pas directement de dépôt sur votre compte GitHub via l'assistant, mais vous pouvez publier ou télécharger tout le projet en un clic depuis l'interface :

1. Ouvrez le menu **Paramètres / Export** en haut à droite de Google AI Studio.
2. Choisissez **Push to GitHub** pour créer ou mettre à jour votre dépôt GitHub directement (ou **Download ZIP** pour télécharger l'archive et la pousser manuellement avec `git push`).

## 2. Télécharger l'APK compilé depuis GitHub

Le workflow `.github/workflows/android-ci.yml` compile automatiquement l'application à chaque `push` sur `main` ou `master` :

1. Si `app/google-services.json` n'est pas poussé sur GitHub, ajoutez le secret **`LONGRICH_GOOGLE_SERVICES_JSON_BASE64`** dans **Settings → Secrets and variables → Actions** avec le contenu encodé en Base64 de `app/google-services.json` (pour activer Prospect Manager AI dans l'APK compilé).
2. Sur votre dépôt GitHub, ouvrez l'onglet **Actions**.
3. Cliquez sur la dernière exécution **Build Android APK & Webhook**.
4. Dans la section **Artifacts**, téléchargez **ProspectManager-debug-apk** (`app-debug.apk`).
5. *(Optionnel)* Si vous créez un tag de version (ex. `git tag v1.0.0 && git push origin v1.0.0`), l'APK est automatiquement publié dans l'onglet **Releases** de GitHub.

Vous pouvez aussi générer directement l'APK/AAB depuis le menu de Google AI Studio.

## 3. Configuration des Webhooks GitHub

### A. Webhook sortant (GitHub -> votre serveur / Discord / Make / n8n)
1. Sur GitHub, allez dans **Settings → Webhooks → Add webhook**.
2. Renseignez votre **Payload URL**, choisissez `application/json`, ajoutez un secret de vérification, puis sélectionnez les événements souhaités (`push`, `release`, `workflow_run`).
3. Pour recevoir une notification uniquement lorsqu'un APK est compilé avec succès, ajoutez un secret **`WEBHOOK_URL`** dans **Settings → Secrets and variables → Actions** : le workflow enverra automatiquement un `POST` JSON avec l'URL du build.

### B. Webhook entrant (Déclencher un build Android à distance)
Le workflow écoute l'événement `repository_dispatch` (`trigger_android_build`). Vous pouvez déclencher une compilation depuis n'importe quel outil externe avec :

```bash
curl -X POST \
  -H "Accept: application/vnd.github+json" \
  -H "Authorization: Bearer VOTRE_GITHUB_PAT" \
  https://api.github.com/repos/VOTRE_UTILISATEUR/VOTRE_DEPOT/dispatches \
  -d '{"event_type":"trigger_android_build"}'
```

## 4. Sauvegarde de vos données

Toutes les données restent stockées localement sur votre téléphone (Room + DataStore). Depuis l'onglet **Admin → Données**, vous pouvez exporter/restaurer une sauvegarde complète en **JSON** ainsi que vos fichiers **CSV** (filleuls, ventes, commissions).
