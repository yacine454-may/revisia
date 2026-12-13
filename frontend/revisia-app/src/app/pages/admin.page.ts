import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Observable } from 'rxjs';
import { Api, errorMessage } from '../core/api';
import { AuthService } from '../core/auth';
import { Role, ROLE_LABELS, User } from '../core/models';

/**
 * [FRONTEND - page administrateur] Validation des comptes enseignants (seul l'administrateur peut donner son accord)
 * et gestion de tous les comptes : rôle, nouveau mot de passe (« mot de passe oublié »), suppression.
 */
// [EXPLICATION] PAGE /admin : page de l'administrateur. Il valide ou refuse les comptes enseignants, change
// les rôles, définit un nouveau mot de passe ou supprime un compte.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-admin-page',
  imports: [FormsModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, MatProgressBarModule,
    MatTooltipModule, DatePipe],
  template: `
    <header class="page-header"><div><h1>Administration</h1><p>Validez les comptes enseignants et gérez les comptes.</p></div></header>
    @if (users.isLoading() || busy()) { <mat-progress-bar mode="indeterminate" /> }

    <!-- [EXPLICATION] Les 4 compteurs du haut : comptes, étudiants, enseignants, demandes en attente. -->
    <div class="kpis">
      <div class="card kpi"><mat-icon>group</mat-icon><strong>{{ list().length }}</strong><span>comptes</span></div>
      <div class="card kpi"><mat-icon>school</mat-icon><strong>{{ count('STUDENT') }}</strong><span>étudiants</span></div>
      <div class="card kpi"><mat-icon>co_present</mat-icon><strong>{{ count('TEACHER') }}</strong><span>enseignants</span></div>
      <div class="card kpi" [class.alert]="pending().length"><mat-icon>pending_actions</mat-icon><strong>{{ pending().length }}</strong><span>demandes en attente</span></div>
    </div>

    <section class="card">
      <!-- [EXPLICATION] Liste des enseignants qui attendent l'accord de l'administrateur (approved = false). -->
      <h2><mat-icon>how_to_reg</mat-icon> Demandes de comptes enseignants</h2>
      @for (u of pending(); track u.id) {
        <div class="request">
          @if (u.avatarUrl) { <img [src]="u.avatarUrl" alt="" /> } @else { <span class="initial">{{ u.name[0] }}</span> }
          <div class="spacer"><strong>{{ u.name }}</strong><p class="muted small">{{ u.email }} · demandé le {{ u.createdAt | date: 'dd/MM/yyyy HH:mm' }}</p></div>
          <button mat-stroked-button class="danger" (click)="refuse(u)"><mat-icon>close</mat-icon> Refuser</button>
          <button mat-flat-button (click)="approve(u)"><mat-icon>check</mat-icon> Accepter</button>
        </div>
      } @empty {
        <p class="muted">Aucune demande en attente.</p>
      }
    </section>

    <section class="card">
      <div class="row">
        <!-- [EXPLICATION] Tableau de tous les comptes, filtré par la barre de recherche. -->
        <h2><mat-icon>manage_accounts</mat-icon> Tous les comptes</h2>
        <span class="spacer"></span>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-icon matPrefix>search</mat-icon>
          <input matInput placeholder="Nom ou e-mail" [(ngModel)]="search" />
        </mat-form-field>
      </div>
      <table class="table">
        <tr><th>Utilisateur</th><th>Rôle</th><th>Statut</th><th>Créé le</th><th></th></tr>
        @for (u of filtered(); track u.id) {
          <tr>
            <td><strong>{{ u.name }}</strong><br /><span class="muted small">{{ u.email }}</span></td>
            <td>
              @if (u.id === me()) {
                <span class="chip primary">{{ labels[u.role] }}</span>
              } @else {
                <select class="role-select" (change)="changeRole(u, $any($event.target).value)" aria-label="Rôle">
                  @for (r of roles; track r) { <option [value]="r" [selected]="r === u.role">{{ labels[r] }}</option> }
                </select>
              }
            </td>
            <td>
              @if (u.approved) { <span class="chip ok">Actif</span> } @else { <span class="chip warn">En attente</span> }
            </td>
            <td class="muted small">{{ u.createdAt | date: 'dd/MM/yyyy' }}</td>
            <td class="actions">
              @if (u.id !== me()) {
                <button mat-icon-button (click)="resetPassword(u)" matTooltip="Nouveau mot de passe" aria-label="Nouveau mot de passe"><mat-icon>key</mat-icon></button>
                <button mat-icon-button class="danger" (click)="remove(u)" matTooltip="Supprimer le compte" aria-label="Supprimer le compte"><mat-icon>delete</mat-icon></button>
              }
            </td>
          </tr>
        }
      </table>
    </section>
  `,
  styles: `
    section { margin-bottom: 20px; }
    h2 { display: flex; align-items: center; gap: 10px; font: var(--mat-sys-title-medium); font-weight: 600; margin-bottom: 12px; }
    h2 mat-icon { color: var(--mat-sys-primary); }
    .kpi.alert { border-color: var(--warn); background: var(--warn-bg); }
    .request { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; padding: 12px 0; border-top: 1px solid var(--mat-sys-outline-variant); }
    .request img, .initial { width: 42px; height: 42px; border-radius: 50%; }
    .initial { display: grid; place-items: center; background: var(--mat-sys-primary-container); font-weight: 700; }
    .role-select { padding: 6px 8px; border-radius: 8px; border: 1px solid var(--mat-sys-outline-variant); background: none; color: inherit; font: inherit; }
    .actions { white-space: nowrap; text-align: right; }
    .danger { color: var(--bad); }
  `,
})
// [EXPLICATION] LOGIQUE de la page administrateur.
export class AdminPage {
  private readonly api = inject(Api);
  private readonly snackBar = inject(MatSnackBar);

  // [EXPLICATION] Liste de tous les comptes, chargée depuis user-service (GET /api/admin/users).
  protected readonly users = this.api.adminUsers();
  protected readonly list = computed(() => (this.users.hasValue() ? this.users.value() : []));
  protected readonly pending = computed(() => this.list().filter((u) => !u.approved));
  private readonly auth = inject(AuthService);
  /** L'administrateur ne peut ni changer son propre rôle ni se supprimer. */
  protected readonly me = computed(() => this.auth.user()?.id);
  protected readonly search = signal('');
  protected readonly filtered = computed(() => {
    const term = this.search().trim().toLowerCase();
    return this.list().filter((u) => u.name.toLowerCase().includes(term) || u.email.toLowerCase().includes(term));
  });
  protected readonly busy = signal(false);
  protected readonly labels = ROLE_LABELS;
  protected readonly roles: Role[] = ['STUDENT', 'TEACHER', 'ADMIN'];

  protected count(role: Role): number {
    return this.list().filter((u) => u.role === role && u.approved).length;
  }

  // [EXPLICATION] Bouton Accepter : le compte enseignant est validé et peut se connecter.
  protected approve(user: User): void {
    this.call(this.api.approveUser(user.id), `Compte de ${user.name} validé : il peut se connecter.`, (u) => this.replace(u));
  }

  protected refuse(user: User): void {
    if (!confirm(`Refuser la demande de ${user.name} ? Son compte sera supprimé.`)) return;
    this.call(this.api.deleteUser(user.id), 'Demande refusée.', () => this.drop(user));
  }

  protected changeRole(user: User, role: Role): void {
    this.call(this.api.changeRole(user.id, role), `${user.name} est maintenant ${ROLE_LABELS[role].toLowerCase()}.`, (u) => this.replace(u));
  }

  /** « Mot de passe oublié » : l'administrateur définit un nouveau mot de passe et le communique à l'utilisateur. */
  // [EXPLICATION] « Mot de passe oublié » : l'administrateur tape un nouveau mot de passe et le donne à
  // l'utilisateur.
  protected resetPassword(user: User): void {
    const password = prompt(`Nouveau mot de passe pour ${user.name} (8 caractères minimum) :`);
    if (!password) return;
    this.call(this.api.resetPassword(user.id, password), 'Mot de passe changé.', () => {});
  }

  protected remove(user: User): void {
    if (!confirm(`Supprimer définitivement le compte de ${user.name} ?`)) return;
    this.call(this.api.deleteUser(user.id), 'Compte supprimé.', () => this.drop(user));
  }

  private replace(updated: User): void {
    this.users.update((list) => list?.map((u) => (u.id === updated.id ? updated : u)) ?? []);
  }

  private drop(user: User): void {
    this.users.update((list) => list?.filter((u) => u.id !== user.id) ?? []);
  }

  // [EXPLICATION] Outil commun à toutes les actions : barre de chargement, appel au backend, puis message de
  // réussite ou d'erreur.
  private call<T>(request: Observable<T>, success: string, onSuccess: (value: T) => void): void {
    this.busy.set(true);
    request.subscribe({
      next: (value) => { onSuccess(value); this.busy.set(false); this.snackBar.open(success, 'OK', { duration: 4000 }); },
      error: (e) => { this.busy.set(false); this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 }); this.users.reload(); },
    });
  }
}
