import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { errorMessage } from '../core/api';
import { AuthService } from '../core/auth';

/** [FRONTEND - page] Connexion ou inscription (l'inscription crée un compte étudiant). */
@Component({
  selector: 'app-login-page',
  imports: [FormsModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule],
  template: `
    <div class="login">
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
        <form class="card form" (ngSubmit)="submit()">
          <h2>{{ registering() ? 'Créer un compte étudiant' : 'Connexion' }}</h2>
          <p class="muted">{{ registering() ? 'Quelques secondes suffisent.' : 'Heureux de vous revoir !' }}</p>

          @if (registering()) {
            <mat-form-field appearance="outline">
              <mat-label>Nom complet</mat-label>
              <input matInput name="name" [(ngModel)]="name" autocomplete="name" />
            </mat-form-field>
          }
          <mat-form-field appearance="outline">
            <mat-label>E-mail</mat-label>
            <input matInput type="email" name="email" [(ngModel)]="email" autocomplete="username" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Mot de passe</mat-label>
            <input matInput type="password" name="password" [(ngModel)]="password"
                   [autocomplete]="registering() ? 'new-password' : 'current-password'" />
            @if (registering()) { <mat-hint>8 caractères minimum</mat-hint> }
          </mat-form-field>

          @if (error()) { <p class="error-text" role="alert">{{ error() }}</p> }
          <button mat-flat-button type="submit" [disabled]="!valid() || loading()">
            {{ loading() ? 'Un instant…' : registering() ? 'Créer mon compte' : 'Se connecter' }}
          </button>
          <button mat-button type="button" (click)="registering.set(!registering()); error.set('')">
            {{ registering() ? 'Déjà inscrit ? Se connecter' : "Pas encore de compte ? S'inscrire" }}
          </button>

          @if (!registering()) {
            <div class="demo">
              <span class="muted small">Comptes de démonstration (mot de passe <code>revisia123</code>)</span>
              <div class="row">
                <button mat-stroked-button type="button" (click)="demo('prof1@revisia.dev')"><mat-icon>co_present</mat-icon> Enseignant</button>
                <button mat-stroked-button type="button" (click)="demo('etudiant@revisia.dev')"><mat-icon>person</mat-icon> Étudiant</button>
              </div>
            </div>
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
    .demo { margin-top: 18px; padding-top: 18px; border-top: 1px solid var(--mat-sys-outline-variant); display: flex; flex-direction: column; gap: 10px; }
    .demo .row button { flex: 1; }
    @media (max-width: 860px) {
      .login { grid-template-columns: 1fr; }
      .hero { padding: 32px 20px; gap: 18px; }
      ul { display: none; }
    }
  `,
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly registering = signal(false);
  protected readonly name = signal('');
  protected readonly email = signal('');
  protected readonly password = signal('');
  protected readonly loading = signal(false);
  protected readonly error = signal('');

  /** Mêmes règles que le backend : e-mail valide, 8 caractères à l'inscription, nom obligatoire. */
  protected readonly valid = computed(() =>
    /^\S+@\S+\.\S+$/.test(this.email())
    && this.password().length >= (this.registering() ? 8 : 1)
    && (!this.registering() || this.name().trim() !== ''));

  protected demo(email: string): void {
    this.email.set(email);
    this.password.set('revisia123');
  }

  protected submit(): void {
    const request = this.registering()
      ? this.auth.register(this.name(), this.email(), this.password())
      : this.auth.login(this.email(), this.password());
    this.loading.set(true);
    this.error.set('');
    request.subscribe({
      next: () => this.router.navigateByUrl(this.auth.homeUrl()),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }
}
