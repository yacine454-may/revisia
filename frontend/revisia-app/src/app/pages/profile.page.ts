import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Api, errorMessage } from '../core/api';
import { AuthService } from '../core/auth';

/**
 * [FRONTEND - page] Mon profil (étudiant ou enseignant) : photo, nom, e-mail, mot de passe.
 * Chaque modification est enregistrée dans la base de user-service.
 */
// [EXPLICATION] PAGE /profile : le profil de l'utilisateur connecté : photo, nom, e-mail, mot de passe,
// suppression du compte. Tout est enregistré par user-service.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-profile-page',
  imports: [FormsModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule],
  template: `
    <header class="page-header"><div><h1>Mon profil</h1><p>Vos informations personnelles.</p></div></header>

    @if (auth.user(); as user) {
      <!-- [EXPLICATION] En-tête : la photo (cliquer dessus pour en choisir une autre), le nom, l'e-mail et le rôle. -->
      <section class="card identity">
        <label class="avatar" title="Changer la photo">
          @if (user.avatarUrl) { <img [src]="user.avatarUrl" alt="Photo de profil" /> } @else { <mat-icon>person</mat-icon> }
          <span class="edit"><mat-icon>photo_camera</mat-icon></span>
          <input type="file" accept="image/png,image/jpeg,image/webp" hidden (change)="changeAvatar($event)" />
        </label>
        <div>
          <h2>{{ user.name }}</h2>
          <p class="muted">{{ user.email }}</p>
          <span class="chip primary"><mat-icon>{{ auth.isTeacher() ? 'co_present' : 'school' }}</mat-icon>
            {{ auth.isTeacher() ? 'Enseignant' : 'Étudiant' }}</span>
        </div>
      </section>

      <div class="two-columns">
        <!-- [EXPLICATION] Formulaire « Informations » : nom et e-mail, enregistrés par saveProfile(). -->
        <form class="card stack" (ngSubmit)="saveProfile()">
          <h3><mat-icon>badge</mat-icon> Informations</h3>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Nom complet</mat-label>
            <input matInput name="name" [(ngModel)]="name" autocomplete="name" />
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>E-mail</mat-label>
            <input matInput type="email" name="email" [(ngModel)]="email" autocomplete="email" />
          </mat-form-field>
          <button mat-flat-button type="submit" [disabled]="!profileValid() || saving()"><mat-icon>save</mat-icon> Enregistrer</button>
        </form>

        <!-- [EXPLICATION] Formulaire « Mot de passe » : il faut l'ancien et deux fois le nouveau. -->
        <form class="card stack" (ngSubmit)="savePassword()">
          <h3><mat-icon>lock</mat-icon> Mot de passe</h3>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Mot de passe actuel</mat-label>
            <input matInput type="password" name="current" [(ngModel)]="currentPassword" autocomplete="current-password" />
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Nouveau mot de passe (8 caractères minimum)</mat-label>
            <input matInput type="password" name="new" [(ngModel)]="newPassword" autocomplete="new-password" />
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Confirmer le nouveau mot de passe</mat-label>
            <input matInput type="password" name="confirm" [(ngModel)]="confirmPassword" autocomplete="new-password" />
          </mat-form-field>
          @if (confirmPassword() && confirmPassword() !== newPassword()) {
            <p class="error-text small">Les deux mots de passe ne correspondent pas.</p>
          }
          <button mat-flat-button type="submit" [disabled]="!passwordValid() || saving()"><mat-icon>key</mat-icon> Changer le mot de passe</button>
        </form>
      </div>

      <!-- [EXPLICATION] Zone de suppression du compte (cachée pour l'administrateur). -->
      @if (!auth.isAdmin()) {
        <section class="card danger-zone">
          <h3><mat-icon>delete_forever</mat-icon> Supprimer mon compte</h3>
          <p class="muted">Votre compte sera supprimé définitivement. Vos résultats restent dans les statistiques de vos enseignants.</p>
          <div class="row">
            <mat-form-field appearance="outline" subscriptSizing="dynamic">
              <mat-label>Mot de passe</mat-label>
              <input matInput type="password" [(ngModel)]="deletePassword" autocomplete="current-password" />
            </mat-form-field>
            <button mat-stroked-button class="danger" (click)="deleteAccount()" [disabled]="!deletePassword() || saving()">
              <mat-icon>delete</mat-icon> Supprimer définitivement
            </button>
          </div>
        </section>
      }
    }
  `,
  styles: `
    .identity { display: flex; align-items: center; gap: 24px; flex-wrap: wrap; margin-bottom: 20px; }
    .identity h2 { font: var(--mat-sys-headline-small); font-weight: 700; }
    .identity .chip { margin-top: 10px; }
    .avatar { position: relative; display: grid; place-items: center; width: 96px; height: 96px; border-radius: 50%; cursor: pointer;
              background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); }
    .avatar img { width: 100%; height: 100%; border-radius: 50%; object-fit: cover; }
    .avatar > mat-icon { font-size: 44px; width: 44px; height: 44px; }
    .edit { position: absolute; right: -2px; bottom: -2px; display: grid; place-items: center; width: 32px; height: 32px; border-radius: 50%;
            background: var(--mat-sys-primary); color: var(--mat-sys-on-primary); border: 3px solid var(--mat-sys-surface-container-lowest); }
    .edit mat-icon { font-size: 16px; width: 16px; height: 16px; }
    .two-columns { display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 20px; align-items: start; }
    h3 { display: flex; align-items: center; gap: 8px; font: var(--mat-sys-title-medium); font-weight: 600; }
    h3 mat-icon { color: var(--mat-sys-primary); }
    form button { align-self: flex-start; }
    .danger-zone { margin-top: 20px; border-color: var(--bad); display: flex; flex-direction: column; gap: 10px; }
    .danger-zone h3 mat-icon, .danger { color: var(--bad); }
  `,
})
// [EXPLICATION] LOGIQUE de la page : les champs du formulaire (signaux) et les fonctions qui appellent l'API.
export class ProfilePage {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(Api);
  private readonly snackBar = inject(MatSnackBar);

  // Formulaire pré-rempli avec les informations actuelles.
  protected readonly name = signal(this.auth.user()?.name ?? '');
  protected readonly email = signal(this.auth.user()?.email ?? '');
  protected readonly currentPassword = signal('');
  protected readonly newPassword = signal('');
  protected readonly confirmPassword = signal('');
  protected readonly deletePassword = signal('');
  protected readonly saving = signal(false);

  /** Mêmes règles que le backend. */
  protected readonly profileValid = computed(() => this.name().trim() !== '' && /^\S+@\S+\.\S+$/.test(this.email()));
  protected readonly passwordValid = computed(() =>
    this.currentPassword() !== '' && this.newPassword().length >= 8 && this.newPassword() === this.confirmPassword());

  // [EXPLICATION] Envoie le nom et l'e-mail au backend ; il renvoie un nouveau jeton, enregistré par
  // auth.save().
  protected saveProfile(): void {
    this.saving.set(true);
    this.api.updateProfile(this.name().trim(), this.email().trim()).subscribe({
      next: (session) => {
        this.auth.save(session); // nouveau JWT + nom à jour partout (barre latérale...)
        this.done('Profil enregistré.');
      },
      error: (e) => this.done(errorMessage(e)), // ex. « Un compte existe déjà avec cet e-mail »
    });
  }

  protected savePassword(): void {
    this.saving.set(true);
    this.api.changePassword(this.currentPassword(), this.newPassword()).subscribe({
      next: () => {
        this.currentPassword.set('');
        this.newPassword.set('');
        this.confirmPassword.set('');
        this.done('Mot de passe changé.');
      },
      error: (e) => this.done(errorMessage(e)), // ex. « Le mot de passe actuel est incorrect »
    });
  }

  // [EXPLICATION] Photo choisie : elle est envoyée à user-service, puis affichée partout (menu, profil).
  protected changeAvatar(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (!file) return;
    this.api.uploadAvatar(file).subscribe({
      next: (user) => { this.auth.updateUser(user); this.done('Photo mise à jour.'); },
      error: (e) => this.done(errorMessage(e)),
    });
  }

  protected deleteAccount(): void {
    if (!confirm('Supprimer définitivement votre compte ?')) return;
    this.saving.set(true);
    this.api.deleteAccount(this.deletePassword()).subscribe({
      next: () => { this.done('Compte supprimé.'); this.auth.logout(); },
      error: (e) => this.done(errorMessage(e)),
    });
  }

  private done(message: string): void {
    this.saving.set(false);
    this.snackBar.open(message, 'OK', { duration: 4000 });
  }
}
