# Prompt à coller dans Google AI Studio (mode Build)

Copie tout ce qui est sous la ligne, puis colle-le dans AI Studio.

---

Crée une application web mobile-first, en français, qui sert d'outil PRIVÉ pour gérer mon business de marketing de réseau (MLM) avec Longrich. L'application est personnelle : un seul propriétaire, connecté par mot de passe. Elle doit être légère, rapide sur une connexion faible, et simple à utiliser au téléphone.

## Technique

- React + Vite + TypeScript + Tailwind CSS.
- Pas de backend obligatoire : les données sont stockées localement (IndexedDB ou localStorage), avec une couche de stockage séparée pour pouvoir brancher Supabase plus tard.
- Sauvegarde et restauration : export et import de toutes les données en JSON, et export CSV des filleuls, ventes et commissions.
- Devise : FCFA, format « 12 500 F ».
- Interface sombre ou claire au choix, menu en bas sur mobile, menu latéral sur grand écran.

## Écrans

### 1. Connexion
- Mot de passe du propriétaire (création au premier lancement), avec bouton afficher/masquer le mot de passe.
- Possibilité de changer le mot de passe dans l'espace administratif.

### 2. Tableau de bord
- Objectif du mois (montant de ventes et nombre de nouveaux filleuls) avec barre de progression.
- Cartes : ventes du mois, commissions du mois, cashback du mois, nombre de filleuls actifs, relances à faire aujourd'hui.
- Liste courte « À faire aujourd'hui » (relances du jour).

### 3. Filleuls et prospects
- Fiche : nom, téléphone WhatsApp, pays, statut (prospect, contacté, inscrit, actif, inactif), niveau/pack Longrich (Étudiant, Q-Silver, Silver, Gold, Platine, VIP), date d'inscription, parrain direct (optionnel), notes.
- Recherche, filtres par statut et par pays, tri par date.
- Bouton « Écrire sur WhatsApp » qui ouvre un lien wa.me avec un message prérempli.

### 4. Ventes et commissions
- Enregistrer une vente : client (filleul ou client simple), produit, quantité, prix partenaire (achat), prix de vente, date, statut (en attente, confirmée, annulée).
- Marge calculée automatiquement. Prix de vente par défaut = prix partenaire × 1,2 (modifiable).
- Commissions et cashback créditées seulement quand je confirme la vente (jamais automatiquement).
- Portefeuille : solde disponible, historique des gains, demandes de retrait (à partir d'un seuil modifiable, 10 000 F par défaut).
- Catalogue produits personnel : nom, catégorie, prix partenaire, prix de vente, photo (optionnelle).

### 5. Relances clients
- Créer un rappel lié à un client ou filleul : date, motif (relance paiement, nouvelle commande, suivi, anniversaire), message modèle.
- Modèles de messages WhatsApp en français, modifiables, avec variables {nom}, {produit}, {montant}.
- Vue « Aujourd'hui / En retard / À venir », bouton « Envoyer sur WhatsApp » puis « Marquer comme fait ».
- Notification visuelle dans l'application pour les rappels du jour.

### 6. Espace administratif (protégé par le même mot de passe)
- Paramètres modifiables : taux de commission du parrain (5 % par défaut), taux de cashback (2 % par défaut), coefficient de prix de vente (1,2 par défaut), seuil de retrait, objectifs mensuels, nom affiché, devise.
- Gestion des listes : pays, packs d'adhésion et leurs montants, catégories de produits, modèles de messages.
- Gestion des données : sauvegarde/restauration JSON, exports CSV, remise à zéro avec double confirmation.
- Journal d'activité : dernières actions (vente confirmée, retrait, modification de paramètre).
- Changement de mot de passe.

## Qualité

- Interface en français, textes clairs, boutons assez grands pour le téléphone.
- États vides utiles (message + bouton d'action), validation des formulaires, confirmation avant toute suppression.
- Code organisé : `src/components`, `src/pages`, `src/lib` (stockage, calculs), `src/types`.

## Prêt pour GitHub

Génère le projet de façon à ce que je puisse le télécharger tel quel et le publier sur GitHub :
- `package.json` complet avec scripts `dev`, `build`, `preview`.
- `README.md` en français : présentation, installation, lancement, build, sauvegarde des données.
- `.gitignore` adapté (node_modules, dist, fichiers .env).
- `.env.example` avec les variables optionnelles (par exemple pour Supabase plus tard), sans aucune clé réelle.
- Un workflow GitHub Actions (`.github/workflows/deploy.yml`) qui construit le projet et le publie sur GitHub Pages, avec la bonne valeur `base` dans la configuration Vite.
- Aucune clé secrète écrite dans le code.

Commence par me proposer la structure des écrans en quelques lignes, puis construis l'application complète.
