import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { errorMessage } from '../core/api';
import { AuthService } from '../core/auth';
import { Role } from '../core/models';

/** [FRONTEND - page] Connexion ou inscription (l'utilisateur choisit : étudiant ou enseignant). */
// [EXPLICATION] PAGE /login : connexion et inscription. Le formulaire envoie l'e-mail et le mot de passe à
// user-service, qui renvoie un jeton JWT.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-login-page',
  imports: [FormsModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule],
  template: `
    <div class="login">
      <!-- [EXPLICATION] Partie gauche : présentation de RévisIA (texte fixe). -->
      <section class="hero">
        <div class="brand"><span class="logo"><mat-icon>auto_awesome</mat-icon></span>RévisIA</div>
        <h1>Révisez mieux avec des quiz <span>validés par vos enseignants</span>.</h1>
        <ul>
          <li><mat-icon>picture_as_pdf</mat-icon> L'enseignant dépose son cours en PDF</li>
          <li><mat-icon>auto_awesome</mat-icon> L'IA propose un quiz, l'enseignant le relit et le publie</li>
          <li><mat-icon>psychology</mat-icon> L'étudiant s'entraîne et reçoit des explications</li>
        </ul>
      </section>

      <section class="panel">
        <!-- [EXPLICATION] Le formulaire. (ngSubmit) = appelle submit() quand on valide. Le même formulaire sert à la connexion et à l'inscription. -->
        <form class="card form" (ngSubmit)="submit()">
          <h2>{{ registering() ? 'Créer un compte' : 'Connexion' }}</h2>
          <p class="muted">{{ registering() ? 'Quelques secondes suffisent.' : 'Heureux de vous revoir !' }}</p>

          @if (registering()) {
            <!-- [EXPLICATION] Inscription seulement : choix du rôle, Étudiant ou Enseignant. -->
            <div class="roles" role="radiogroup" aria-label="Je suis">
              @for (r of roles; track r.value) {
                <button type="button" class="role" [class.selected]="role() === r.value" (click)="role.set(r.value)"
                        role="radio" [attr.aria-checked]="role() === r.value">
                  <mat-icon>{{ r.icon }}</mat-icon><strong>{{ r.label }}</strong><span>{{ r.hint }}</span>
                </button>
              }
            </div>
            <mat-form-field appearance="outline">
              <mat-label>Nom complet</mat-label>
              <input matInput name="name" [(ngModel)]="name" autocomplete="name" />
            </mat-form-field>
          }
          <mat-form-field appearance="outline">
            <mat-label>E-mail</mat-label>
            <!-- [EXPLICATION] [(ngModel)] relie le champ au signal email de la classe : ce que l'utilisateur tape y est rangé automatiquement. -->
            <input matInput type="email" name="email" [(ngModel)]="email" autocomplete="username" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Mot de passe</mat-label>
            <input matInput type="password" name="password" [(ngModel)]="password"
                   [autocomplete]="registering() ? 'new-password' : 'current-password'" />
            @if (registering()) { <mat-hint>8 caractères minimum</mat-hint> }
          </mat-form-field>

          @if (error()) { <p class="error-text" role="alert">{{ error() }}</p> }
          @if (info()) { <p class="info" role="status">{{ info() }}</p> }
          <!-- [EXPLICATION] [disabled] : le bouton est grisé tant que le formulaire n'est pas valide (voir valid() dans la classe). -->
          <button mat-flat-button type="submit" [disabled]="!valid() || loading()">
            {{ loading() ? 'Un instant…' : registering() ? 'Créer mon compte' : 'Se connecter' }}
          </button>
          <button mat-button type="button" (click)="registering.set(!registering()); error.set(''); info.set('')">
            {{ registering() ? 'Déjà inscrit ? Se connecter' : "Pas encore de compte ? S'inscrire" }}
          </button>
          @if (registering() && role() === 'TEACHER') {
            <p class="muted small center">Un compte enseignant doit être validé par l'administrateur avant la première connexion.</p>
          }
          @if (!registering()) {
            <p class="muted small center">Mot de passe oublié ? Demandez à l'administrateur de vous en attribuer un nouveau.</p>
          }

        </form>
      </section>
    </div>
  `,
  styles: `
    .login { min-height: 100vh; display: grid; grid-template-columns: 1.1fr 1fr; }
    .hero { display: flex; flex-direction: column; justify-content: center; gap: 32px; padding: 48px clamp(24px, 6vw, 88px);
            background: var(--gradient); color: #fff; }
    .brand { display: flex; align-items: center; gap: 12px; font-size: 22px; font-weight: 800; }
    .logo { display: grid; place-items: center; width: 44px; height: 44px; border-radius: 14px; background: rgb(255 255 255 / 20%); }
    h1 { font-size: clamp(30px, 3.6vw, 46px); line-height: 1.12; font-weight: 800; max-width: 560px; }
    h1 span { opacity: 0.8; }
    ul { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 14px; font-size: 17px; }
    li { display: flex; align-items: center; gap: 12px; }
    li mat-icon { display: grid; place-items: center; width: 36px; height: 36px; border-radius: 10px; background: rgb(255 255 255 / 18%); }
    .panel { display: grid; place-items: center; padding: 32px 16px; }
    .form { width: 100%; max-width: 420px; display: flex; flex-direction: column; gap: 6px; padding: 32px; }
    h2 { font: var(--mat-sys-headline-small); font-weight: 700; }
    .form > .muted { margin-bottom: 18px; }
    .form > button { height: 46px; }
    .info { padding: 12px 14px; border-radius: 12px; background: var(--ok-bg); color: var(--ok); }
    .center { text-align: center; }
    .roles { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-bottom: 14px; }
    .role { display: flex; flex-direction: column; align-items: flex-start; gap: 2px; padding: 14px; text-align: left; cursor: pointer;
            border: 1.5px solid var(--mat-sys-outline-variant); border-radius: 14px; background: none; color: inherit; font: inherit; }
    .role:hover { border-color: var(--mat-sys-primary); }
    .role.selected { border-color: var(--mat-sys-primary); background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); }
    .role mat-icon { margin-bottom: 6px; color: var(--mat-sys-primary); }
    .role span { font: var(--mat-sys-body-small); opacity: 0.8; }
    @media (max-width: 860px) {
      .login { grid-template-columns: 1fr; }
      .hero { padding: 32px 20px; gap: 18px; }
      ul { display: none; }
    }
  `,
})
// [EXPLICATION] LOGIQUE de la page. signal('') = une valeur qui, quand elle change, met à jour l'affichage
// toute seule.
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly roles: { value: Role; label: string; hint: string; icon: string }[] = [
    { value: 'STUDENT', label: 'Étudiant', hint: 'Je passe des quiz', icon: 'school' },
    { value: 'TEACHER', label: 'Enseignant', hint: 'Je crée des quiz', icon: 'co_present' },
  ];

  protected readonly registering = signal(false);
  protected readonly role = signal<Role>('STUDENT');
  protected readonly name = signal('');
  protected readonly email = signal('');
  protected readonly password = signal('');
  protected readonly loading = signal(false);
  protected readonly error = signal('');
  protected readonly info = signal('');

  /** Mêmes règles que le backend : e-mail valide, 8 caractères à l'inscription, nom obligatoire. */
  // [EXPLICATION] Le formulaire est-il valide ? E-mail correct, mot de passe d'au moins 8 caractères à
  // l'inscription, nom rempli.
  protected readonly valid = computed(() =>
    /^\S+@\S+\.\S+$/.test(this.email())
    && this.password().length >= (this.registering() ? 8 : 1)
    && (!this.registering() || this.name().trim() !== ''));

  // [EXPLICATION] Clic sur le bouton : connexion (auth.login) ou inscription (auth.register), puis
  // redirection vers la page d'accueil du rôle.
  protected submit(): void {
    const request = this.registering()
      ? this.auth.register(this.name(), this.email(), this.password(), this.role())
      : this.auth.login(this.email(), this.password());
    this.loading.set(true);
    this.error.set('');
    this.info.set('');
    request.subscribe({
      next: (response) => {
        if (response.token) {
          this.router.navigateByUrl(this.auth.homeUrl());
          return;
        }
        // Enseignant : compte créé mais en attente de l'accord de l'administrateur.
        this.loading.set(false);
        this.registering.set(false);
        this.password.set('');
        this.info.set("Demande envoyée : l'administrateur doit valider votre compte enseignant. Vous pourrez vous connecter ensuite.");
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }
}
