# Données de RévisIA (copie du 13/12/2026)

Copie des données de l'application : les 4 bases H2 (`db/`) et les fichiers déposés (`storage/` : PDF des cours, couvertures, avatars).
L'application les lit dans `%USERPROFILE%\.revisia`. Pour les utiliser sur un autre PC, **avant le premier lancement** :

```powershell
.\backend\scripts\stop-all.ps1
New-Item -ItemType Directory -Force "$env:USERPROFILE\.revisia" | Out-Null
Copy-Item -Recurse -Force .\donnees-revisia\db, .\donnees-revisia\storage "$env:USERPROFILE\.revisia\"
.\backend\scripts\start-all.ps1
```

Ne pas lancer avec `-Reset` ensuite : cette option efface `%USERPROFILE%\.revisia` et recrée les données de démonstration.
