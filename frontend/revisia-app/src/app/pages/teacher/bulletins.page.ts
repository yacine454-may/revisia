import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Api, errorMessage } from '../../core/api';
import { mention } from '../../core/models';

/**
 * [FRONTEND - page enseignant] Bulletins : pour chaque étudiant, sa note à chacun des quiz de l'enseignant et sa moyenne.
 * Notes : GraphQL bulletins(quizIds) (attempt-service) ; noms et avatars : GET /api/users?ids=… (user-service).
 */
// [EXPLICATION] PAGE /teacher/bulletins : les BULLETINS des étudiants : pour chacun, ses notes aux quiz
// publiés de l'enseignant et sa moyenne. Notes : attempt-service (GraphQL) ; noms : user-service.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-bulletins-page',
  imports: [FormsModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, MatProgressBarModule, DatePipe, DecimalPipe],
  template: `
    <header class="page-header no-print">
      <div><h1>Bulletins</h1><p>Les notes de chaque étudiant à vos quiz publiés.</p></div>
    </header>
    @if (bulletins.isLoading() || users.isLoading()) { <mat-progress-bar mode="indeterminate" class="no-print" /> }
    @if (bulletins.error(); as error) { <p class="empty">{{ message(error) }}</p> }

    @if (rows().length) {
      <div class="layout">
        <!-- [EXPLICATION] Colonne de gauche : la liste des étudiants, avec une recherche et leur moyenne. -->
        <aside class="card students no-print">
          <mat-form-field appearance="outline" subscriptSizing="dynamic" class="full-width">
            <mat-icon matPrefix>search</mat-icon>
            <input matInput placeholder="Rechercher un étudiant" [(ngModel)]="search" />
          </mat-form-field>
          <p class="muted small">{{ filtered().length }} étudiant(s)</p>
          <div class="list">
            @for (row of filtered(); track row.studentId) {
              <button class="student" [class.selected]="row.studentId === selected()" (click)="selected.set(row.studentId)">
                @if (row.avatarUrl) { <img [src]="row.avatarUrl" alt="" /> }
                <span class="who"><strong>{{ row.name }}</strong><small>{{ row.quizCount }} quiz</small></span>
                <span class="chip" [class]="'chip ' + mentionOf(row.average).color">{{ row.average | number: '1.1-1' }}</span>
              </button>
            }
          </div>
        </aside>

        <!-- [EXPLICATION] Partie droite : le bulletin de l'étudiant sélectionné (notes, moyenne, appréciation), imprimable. -->
        @if (current(); as b) {
          <section class="bulletin">
            <div class="card head">
              @if (b.avatarUrl) { <img [src]="b.avatarUrl" alt="" /> }
              <div class="spacer">
                <h2>{{ b.name }}</h2>
                <p class="muted">{{ b.email }} · {{ b.quizCount }} quiz passé(s)</p>
              </div>
              <div class="average">
                <span class="muted small">Moyenne générale</span>
                <strong>{{ b.average | number: '1.2-2' }} <small>/ 20</small></strong>
                <span class="chip" [class]="'chip ' + mentionOf(b.average).color">{{ mentionOf(b.average).label }}</span>
              </div>
            </div>
            <div class="card" style="padding: 8px">
              <table class="table">
                <tr><th>Quiz</th><th>Date</th><th>Bonnes réponses</th><th>Note / 20</th><th>Résultat</th></tr>
                @for (g of b.grades; track g.quizId) {
                  <tr>
                    <td><strong>{{ g.quizTitle }}</strong></td>
                    <td class="muted">{{ g.submittedAt | date: 'dd/MM/yyyy' }}</td>
                    <td>{{ g.score }} / {{ g.total }}</td>
                    <td><strong [class.error-text]="g.grade20 < 10">{{ g.grade20 | number: '1.1-1' }}</strong></td>
                    <td>
                      @if (g.grade20 >= 10) { <span class="chip ok">Validé</span> } @else { <span class="chip bad">Non validé</span> }
                    </td>
                  </tr>
                }
              </table>
            </div>
            <div class="row no-print">
              <span class="muted small">Données : requête GraphQL bulletins(quizIds) · attempt-service</span>
              <span class="spacer"></span>
              <button mat-stroked-button (click)="print()"><mat-icon>print</mat-icon> Imprimer / PDF</button>
            </div>
          </section>
        }
      </div>
    } @else if (!bulletins.isLoading() && !quizzes.isLoading()) {
      <div class="empty"><mat-icon>assignment</mat-icon><p>Aucun étudiant n'a encore passé vos quiz publiés.</p></div>
    }
  `,
  styles: `
    .layout { display: grid; grid-template-columns: 300px 1fr; gap: 20px; align-items: start; }
    .students { padding: 14px; position: sticky; top: 20px; display: flex; flex-direction: column; gap: 8px; }
    .list { display: flex; flex-direction: column; gap: 4px; max-height: 60vh; overflow: auto; }
    .student { display: flex; align-items: center; gap: 10px; padding: 8px 10px; border: 0; border-radius: 12px; cursor: pointer;
               background: none; color: inherit; font: inherit; text-align: left; }
    .student:hover { background: var(--mat-sys-surface-container); }
    .student.selected { background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); }
    .student img { width: 34px; height: 34px; border-radius: 50%; }
    .who { flex: 1; min-width: 0; display: flex; flex-direction: column; font: var(--mat-sys-body-medium); }
    .who small { opacity: 0.7; }
    .bulletin { display: flex; flex-direction: column; gap: 16px; min-width: 0; }
    .head { display: flex; align-items: center; gap: 18px; flex-wrap: wrap; }
    .head img { width: 64px; height: 64px; border-radius: 50%; }
    .head h2 { font: var(--mat-sys-title-large); font-weight: 700; }
    .average { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; }
    .average strong { font-size: 30px; font-weight: 800; color: var(--mat-sys-primary); }
    .average small { font-size: 16px; font-weight: 500; }
    @media (max-width: 900px) { .layout { grid-template-columns: 1fr; } .students { position: static; } }
    @media print { .no-print { display: none !important; } .layout { display: block; } }
  `,
})
// [EXPLICATION] LOGIQUE de la page.
export class BulletinsPage {
  private readonly api = inject(Api);

  protected readonly quizzes = this.api.myQuizzes();
  /** Seuls les quiz publiés peuvent avoir des tentatives. */
  private readonly quizIds = computed(() =>
    (this.quizzes.hasValue() ? this.quizzes.value() : []).filter((q) => q.status === 'PUBLISHED').map((q) => q.id));
  // [EXPLICATION] Les notes de chaque étudiant aux quiz publiés de l'enseignant (requête GraphQL bulletins).
  protected readonly bulletins = this.api.bulletins(this.quizIds);
  private readonly studentIds = computed(() => (this.bulletins.hasValue() ? this.bulletins.value().map((b) => +b.studentId) : []));
  // [EXPLICATION] Les noms, e-mails et photos des étudiants, demandés à user-service (GET
  // /api/users?ids=...).
  protected readonly users = this.api.usersByIds(this.studentIds);

  /** Bulletins complétés avec le nom, l'e-mail et l'avatar (compte supprimé : « Étudiant n°… »). */
  // [EXPLICATION] Combine les notes et les noms ; un compte supprimé s'affiche « Étudiant n°... ». Liste
  // triée par nom.
  protected readonly rows = computed(() => {
    const users = new Map((this.users.hasValue() ? this.users.value() : []).map((u) => [u.id, u]));
    return (this.bulletins.hasValue() ? this.bulletins.value() : [])
      .map((b) => {
        const user = users.get(+b.studentId);
        return { ...b, name: user?.name ?? `Étudiant n°${b.studentId}`, email: user?.email ?? '', avatarUrl: user?.avatarUrl ?? null };
      })
      .sort((a, b) => a.name.localeCompare(b.name));
  });

  protected readonly search = signal('');
  protected readonly filtered = computed(() =>
    this.rows().filter((r) => r.name.toLowerCase().includes(this.search().trim().toLowerCase())));
  /** Étudiant affiché : le premier de la liste, puis celui sur lequel on clique. */
  protected readonly selected = linkedSignal(() => this.rows()[0]?.studentId ?? null);
  protected readonly current = computed(() => this.rows().find((r) => r.studentId === this.selected()) ?? null);

  protected readonly mentionOf = mention;
  protected readonly message = errorMessage;

  protected print(): void {
    window.print();
  }
}
