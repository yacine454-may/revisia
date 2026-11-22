import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTabsModule } from '@angular/material/tabs';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';
import { errorMessage } from '../../core/auth.interceptor';
import { AuthService } from '../../core/auth.service';
import { AuthResponse } from '../../core/models';

/** [FRONTEND - page] Connexion / inscription (l'inscription crée un compte étudiant). */
@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, MatCardModule, MatTabsModule, MatFormFieldModule, MatInputModule, MatButtonModule,
    MatIconModule, MatProgressBarModule],
  template: `
    <div class="wrapper">
      <div class="hero">
        <mat-icon class="logo">school</mat-icon>
        <h1>RévisIA</h1>
        <p>Des quiz proposés par l'IA, <strong>validés par vos enseignants</strong>.</p>
      </div>
      <mat-card class="card" appearance="outlined">
        @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
        <mat-tab-group mat-stretch-tabs>
          <mat-tab label="Connexion">
            <form [formGroup]="loginForm" (ngSubmit)="login()" class="form">
              <mat-form-field appearance="outline">
                <mat-label>E-mail</mat-label>
                <input matInput type="email" formControlName="email" autocomplete="username" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Mot de passe</mat-label>
                <input matInput type="password" formControlName="password" autocomplete="current-password" />
              </mat-form-field>
              <button mat-flat-button type="submit" [disabled]="loginForm.invalid || loading()">Se connecter</button>
            </form>
            <div class="demo">
              <p><mat-icon inline>info</mat-icon> Comptes de démonstration (mot de passe <code>revisia123</code>) :</p>
              <button mat-stroked-button (click)="fill('prof1@revisia.dev')"><mat-icon>co_present</mat-icon> Enseignant</button>
              <button mat-stroked-button (click)="fillStudent()"><mat-icon>person</mat-icon> Étudiant</button>
            </div>
          </mat-tab>
          <mat-tab label="Inscription étudiant">
            <form [formGroup]="registerForm" (ngSubmit)="register()" class="form">
              <mat-form-field appearance="outline">
                <mat-label>Nom complet</mat-label>
                <input matInput formControlName="name" autocomplete="name" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>E-mail</mat-label>
                <input matInput type="email" formControlName="email" autocomplete="email" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Mot de passe</mat-label>
                <input matInput type="password" formControlName="password" autocomplete="new-password" />
                <mat-hint>8 caractères minimum</mat-hint>
              </mat-form-field>
              <button mat-flat-button type="submit" [disabled]="registerForm.invalid || loading()">Créer mon compte</button>
            </form>
          </mat-tab>
        </mat-tab-group>
        @if (error()) { <p class="error" role="alert"><mat-icon inline>error</mat-icon> {{ error() }}</p> }
      </mat-card>
    </div>
  `,
  styles: `
    .wrapper { min-height: 100vh; display: flex; flex-direction: column; align-items: center; justify-content: center;
               padding: 24px; box-sizing: border-box;
               background: linear-gradient(135deg, var(--mat-sys-primary-container), var(--mat-sys-tertiary-container)); }
    .hero { text-align: center; margin-bottom: 20px; }
    .hero h1 { margin: 4px 0; font: var(--mat-sys-display-small); }
    .logo { font-size: 56px; width: 56px; height: 56px; color: var(--mat-sys-primary); }
    .card { width: 100%; max-width: 420px; }
    .form { display: flex; flex-direction: column; gap: 4px; padding: 20px 20px 8px; }
    .demo { padding: 0 20px 16px; display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
    .demo p { width: 100%; margin: 0; font-size: 13px; color: var(--mat-sys-on-surface-variant); display: flex; align-items: center; gap: 4px; }
    .error { color: #b71c1c; padding: 0 20px 16px; margin: 0; }
  `,
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder).nonNullable;

  protected readonly loading = signal(false);
  protected readonly error = signal('');

  protected readonly loginForm = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  protected readonly registerForm = this.fb.group({
    name: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8)]],
  });

  protected fill(email: string): void {
    this.loginForm.setValue({ email, password: 'revisia123' });
  }

  /** Les e-mails étudiants de démo sont générés (Datafaker) : on prend celui affiché dans le README. */
  protected fillStudent(): void {
    this.fill('etudiant@revisia.dev');
  }

  protected login(): void {
    const { email, password } = this.loginForm.getRawValue();
    this.run(this.auth.login(email, password));
  }

  protected register(): void {
    const { name, email, password } = this.registerForm.getRawValue();
    this.run(this.auth.register(name, email, password));
  }

  private run(request: Observable<AuthResponse>): void {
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
