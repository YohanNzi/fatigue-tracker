# Review instructions

Un échec ici veut dire qu'un utilisateur voit ou modifie les données d'un autre, qu'un jeton JWT est accepté sans être valide, ou qu'une migration détruit des données en production. C'est toujours Important.

- Une affirmation sur le comportement cite un fichier et une ligne.
- Si un bug fait partie d'un motif, le dire, pour que tous les cas soient corrigés.
- Quand une migration Flyway change, vérifier qu'elle n'en modifie pas une déjà poussée et qu'elle ne supprime rien sans le dire.
- Quand l'auth ou un contrôleur change, vérifier le filtrage par utilisateur et les rôles.
- Ignorer les lockfiles, le code généré et ce que la CI vérifie déjà.
- Style et nommage sont des Nits. Cinq au plus.
