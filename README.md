# Belotinator

Petite application Android pour compter les points d'une partie de **Belote bridgée** (en 3000 points),
sans papier ni calcul de tête.

*A small Android app to keep the score of a game of Belote Bridgée.*

## Fonctionnalités

- **Joueurs** : création et suppression de joueurs. Un joueur supprimé reste visible dans les parties
  déjà jouées.
- **Nouvelle partie** : les 4 joueurs sont placés autour de la table, dans l'ordre du jeu (sens des
  aiguilles d'une montre), les partenaires face à face. Les équipes de la dernière partie sont proposées.
- **Saisie d'une manche** : preneur, atout (♣ ♦ ♥ ♠, sans atout, tout atout), premier joueur, annonces
  (belote, tierce, 50, 100, carrés) et points réalisés. Le score de la manche est calculé en direct :
  dedans, capot, multiplicateurs, litige (les points en attente vont au gagnant de la manche suivante).
- **Score toujours visible** en haut de l'écran, avec la progression de chaque équipe vers 3000 points.
- **Suppression d'une manche** (avec annulation possible) : toute la partie est recalculée, et une partie
  terminée peut être rouverte.
- **Historique** de toutes les parties.
- **Statistiques par joueur** : victoires, réussite en preneur et en défense, atouts pris, annonces,
  meilleur partenaire, et quelques anecdotes (série de victoires, bête noire, capots, plus grosse manche…).
- Thème clair et sombre, français et anglais, animations aux couleurs des cartes au début de la partie
  et à la victoire.

## Installation sur un téléphone

L'APK est distribué en dehors du Play Store :

1. Télécharger le fichier `Belotinator-x.y.apk` sur le téléphone.
2. L'ouvrir, et autoriser l'installation d'applications depuis cette source si Android le demande.
3. Si Play Protect affiche « application inconnue », choisir *Installer quand même*.

Une nouvelle version s'installe par-dessus l'ancienne : les joueurs et les parties sont conservés.

## Développement

- Android Studio récent, JDK 21 ou plus.
- `./gradlew assembleDebug` : version de développement.
- `./gradlew testDebugUnitTest` : tests unitaires du moteur de calcul (points, litiges, suppression de manche).

Stack : Java, AGP 9.5, Gradle 9.9, compile/target SDK 37, min SDK 24, Material 3, AndroidX Navigation.
Les versions des dépendances sont centralisées dans `gradle/libs.versions.toml`.

### Structure

- `core/` : le modèle et les calculs (`Belote`, `Round`, `Player`, `DeclarationType`, `RoundType`,
  `PlayerInsights`) et la sauvegarde en JSON (`Storage`).
- `fragments/` : les écrans (accueil, partie, joueurs, statistiques, historique) et les animations
  (`SuitEffects`).

### Générer l'APK signé

1. Copier `keystore.properties.example` en `keystore.properties` (ce fichier n'est jamais commité) et
   remplir le mot de passe du keystore, l'alias (`belotinator-key`) et le mot de passe de la clé.
2. Augmenter `versionCode` (et `versionName`) dans `app/build.gradle.kts` : Android refuse d'installer
   une mise à jour qui n'a pas un `versionCode` plus grand.
3. `./gradlew assembleRelease` : l'APK signé est dans `app/build/outputs/apk/release/`.

Toujours signer avec la même clé (`belotinator-key.jks`) : sinon les téléphones refusent la mise à jour
et il faudrait désinstaller l'application, ce qui efface les données.
