import { DecimalPipe } from '@angular/common';
import { Component, computed, inject, input, linkedSignal } from '@angular/core';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { Api, errorMessage } from '../../core/api';
import { ScoreChartComponent } from '../../shared/components/score-chart.component';

/** [FRONTEND - page enseignant] Tableau de bord des quiz publiés (statistiques en GraphQL). */
// [EXPLICATION] PAGE /teacher/dashboard : TABLEAU DE BORD : les statistiques des quiz publiés (tentatives,
// moyenne, répartition des notes, questions les plus ratées). Données en GraphQL depuis attempt-service.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-dashboard-page',
  imports: [MatFormFieldModule, MatSelectModule, MatIconModule, MatProgressBarModule, DecimalPipe, ScoreChartComponent],
  template: `
    <header class="page-header">
      <div><h1>Tableau de bord</h1><p>Les résultats de vos étudiants sur vos quiz publiés.</p></div>
      <mat-form-field appearance="outline" subscriptSizing="dynamic" class="select">
        <mat-label>Quiz</mat-label>
        <mat-select [(value)]="selected">
          @for (q of published(); track q.id) { <mat-option [value]="q.id">{{ q.title }}</mat-option> }
        </mat-select>
      </mat-form-field>
    </header>

    @if (stats.isLoading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (stats.error(); as error) { <p class="empty">{{ message(error) }}</p> }

    @if (stats.hasValue()) {
      @let s = stats.value();
      <!-- [EXPLICATION] Les 4 chiffres clés du quiz choisi : tentatives, moyenne, meilleure et plus basse note. -->
      <div class="kpis">
        <div class="card kpi"><mat-icon>groups</mat-icon><strong>{{ s.attemptCount }}</strong><span>tentatives</span></div>
        <div class="card kpi"><mat-icon>functions</mat-icon><strong>{{ s.averageGrade20 | number: '1.1-1' }}</strong><span>moyenne /20</span></div>
        <div class="card kpi"><mat-icon>trending_up</mat-icon><strong>{{ s.bestGrade20 }}</strong><span>meilleure note</span></div>
        <div class="card kpi"><mat-icon>trending_down</mat-icon><strong>{{ s.worstGrade20 }}</strong><span>note la plus basse</span></div>
      </div>
      @if (s.attemptCount === 0) {
        <div class="empty"><mat-icon>hourglass_empty</mat-icon><p>Aucun étudiant n'a encore passé ce quiz.</p></div>
      } @else {
        <div class="two-columns">
          <section class="card">
            <h2>Répartition des notes</h2>
            <!-- [EXPLICATION] L'histogramme de la répartition des notes (composant shared/components/score-chart). -->
            <app-score-chart [buckets]="s.distribution" />
          </section>
          <section class="card">
            <!-- [EXPLICATION] Les questions les plus ratées, avec le pourcentage d'échec. -->
            <h2>Questions les plus ratées</h2>
            @for (q of s.mostMissed; track q.questionId) {
              <div class="missed">
                <div class="row"><span class="statement">{{ q.statement }}</span><strong class="rate">{{ q.missRate | number: '1.0-1' }} %</strong></div>
                <div class="bar"><div [style.width.%]="q.missRate"></div></div>
                <span class="muted small">{{ q.missed }} échec(s) sur {{ q.answered }}</span>
              </div>
            } @empty { <p class="muted">Aucune question ratée : bravo à vos étudiants !</p> }
          </section>
        </div>
      }
    } @else if (!published().length && !quizzes.isLoading()) {
      <div class="empty"><mat-icon>insights</mat-icon><p>Publiez un quiz pour voir ici les résultats de vos étudiants.</p></div>
    }

    <!-- [EXPLICATION] Tableau « Vue d'ensemble » : tous les quiz publiés, avec leurs tentatives et leur moyenne. Un clic sur une ligne choisit ce quiz. -->
    @if (overview.hasValue() && overview.value().length) {
      <h2 class="section-title">Vue d'ensemble</h2>
      <div class="card" style="padding: 8px">
        <table class="table">
          <tr><th>Quiz</th><th>Tentatives</th><th>Moyenne /20</th></tr>
          @for (o of overview.value(); track o.quizId) {
            <tr class="clickable" (click)="selected.set(+o.quizId)">
              <td><strong>{{ titleOf(+o.quizId) }}</strong></td>
              <td>{{ o.attemptCount }}</td>
              <td>{{ o.averageGrade20 | number: '1.1-1' }}</td>
            </tr>
          }
        </table>
      </div>
    }
  `,
  styles: `
    .select { min-width: 300px; }
    .two-columns { display: grid; grid-template-columns: repeat(auto-fit, minmax(340px, 1fr)); gap: 20px; }
    h2 { font: var(--mat-sys-title-medium); font-weight: 600; margin-bottom: 16px; }
    .missed { margin-bottom: 16px; }
    .missed .row { justify-content: space-between; flex-wrap: nowrap; }
    .statement { font: var(--mat-sys-body-medium); }
    .rate { white-space: nowrap; }
    .bar { height: 8px; margin: 6px 0 4px; border-radius: 4px; overflow: hidden; background: var(--mat-sys-surface-container-high); }
    .bar div { height: 100%; border-radius: 4px; background: var(--bad); }
  `,
})
// [EXPLICATION] LOGIQUE de la page.
export class DashboardPage {
  /** ?quizId=... quand on arrive depuis « Mes quiz ». */
  readonly quizId = input<string>();

  private readonly api = inject(Api);
  protected readonly quizzes = this.api.myQuizzes();
  protected readonly published = computed(() =>
    (this.quizzes.hasValue() ? this.quizzes.value() : []).filter((q) => q.status === 'PUBLISHED'));

  /** Quiz de l'URL, sinon le premier publié ; changer la sélection recharge les statistiques. */
  // [EXPLICATION] Le quiz affiché : celui de l'adresse (?quizId=), sinon le premier publié.
  protected readonly selected = linkedSignal(() => Number(this.quizId()) || this.published()[0]?.id || null);
  // [EXPLICATION] Statistiques du quiz choisi (requête GraphQL quizStats). Changer de quiz relance la requête
  // toute seule.
  protected readonly stats = this.api.quizStats(this.selected);
  protected readonly overview = this.api.statsOverview(() => this.published().map((q) => q.id));
  protected readonly message = errorMessage;

  protected titleOf(quizId: number): string {
    return this.published().find((q) => q.id === quizId)?.title ?? '';
  }
}
