import { DecimalPipe } from '@angular/common';
import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { AttemptApi, QuizApi } from '../../core/api';
import { errorMessage } from '../../core/auth.interceptor';
import { QuizStats, QuizSummary } from '../../core/models';
import { ScoreChartComponent } from '../../shared/components/score-chart.component';

type Overview = Pick<QuizStats, 'quizId' | 'attemptCount' | 'averageGrade20'>;

/** [FRONTEND - page enseignant] Tableau de bord : tentatives, moyenne, répartition des notes, questions les plus ratées (GraphQL). */
@Component({
  selector: 'app-dashboard-page',
  imports: [MatCardModule, MatFormFieldModule, MatSelectModule, MatIconModule, MatProgressBarModule, MatTableModule,
    DecimalPipe, ScoreChartComponent],
  template: `
    <div class="page-header">
      <div><h1>Tableau de bord</h1><p>Résultats de vos quiz publiés.</p></div>
      <mat-form-field appearance="outline" subscriptSizing="dynamic" class="select">
        <mat-label>Quiz</mat-label>
        <mat-select [value]="selected()" (selectionChange)="selected.set($event.value)">
          @for (q of published(); track q.id) { <mat-option [value]="q.id">{{ q.title }}</mat-option> }
        </mat-select>
      </mat-form-field>
    </div>

    @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (error()) { <p class="empty">{{ error() }}</p> }

    @if (stats(); as s) {
      <div class="kpis">
        <div class="kpi"><mat-icon>groups</mat-icon><strong>{{ s.attemptCount }}</strong><span>tentatives</span></div>
        <div class="kpi"><mat-icon>functions</mat-icon><strong>{{ s.averageGrade20 | number: '1.1-1' }}</strong><span>moyenne /20</span></div>
        <div class="kpi"><mat-icon>trending_up</mat-icon><strong>{{ s.bestGrade20 }}</strong><span>meilleure note</span></div>
        <div class="kpi"><mat-icon>trending_down</mat-icon><strong>{{ s.worstGrade20 }}</strong><span>plus basse</span></div>
      </div>
      @if (s.attemptCount === 0) {
        <div class="empty"><mat-icon>hourglass_empty</mat-icon><p>Aucun étudiant n'a encore passé ce quiz.</p></div>
      } @else {
        <div class="two-cols">
          <mat-card appearance="outlined">
            <mat-card-header><mat-card-title>Répartition des notes</mat-card-title></mat-card-header>
            <mat-card-content><app-score-chart [buckets]="s.distribution" /></mat-card-content>
          </mat-card>
          <mat-card appearance="outlined">
            <mat-card-header><mat-card-title>Questions les plus ratées</mat-card-title></mat-card-header>
            <mat-card-content>
              @for (q of s.mostMissed; track q.questionId) {
                <div class="missed">
                  <div class="label"><span>{{ q.statement }}</span><strong>{{ q.missRate }} %</strong></div>
                  <div class="bar"><div [style.width.%]="q.missRate"></div></div>
                  <span class="muted small">{{ q.missed }} échec(s) sur {{ q.answered }}</span>
                </div>
              } @empty { <p class="muted">Aucune question ratée : bravo à vos étudiants !</p> }
            </mat-card-content>
          </mat-card>
        </div>
      }
    }

    @if (overview().length) {
      <h2>Vue d'ensemble</h2>
      <table mat-table [dataSource]="overview()" class="full-width">
        <ng-container matColumnDef="title">
          <th mat-header-cell *matHeaderCellDef>Quiz</th>
          <td mat-cell *matCellDef="let o">{{ titleOf(o.quizId) }}</td>
        </ng-container>
        <ng-container matColumnDef="attempts">
          <th mat-header-cell *matHeaderCellDef>Tentatives</th>
          <td mat-cell *matCellDef="let o">{{ o.attemptCount }}</td>
        </ng-container>
        <ng-container matColumnDef="average">
          <th mat-header-cell *matHeaderCellDef>Moyenne /20</th>
          <td mat-cell *matCellDef="let o">{{ o.averageGrade20 | number: '1.1-1' }}</td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns" (click)="selected.set(+row.quizId)" class="clickable"></tr>
      </table>
    }
  `,
  styles: `
    .select { min-width: 300px; }
    .kpis { display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 12px; margin-bottom: 16px; }
    .kpi { display: flex; flex-direction: column; align-items: center; padding: 16px; border-radius: 12px;
           background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); }
    .kpi strong { font-size: 30px; line-height: 1.2; }
    .two-cols { display: grid; grid-template-columns: repeat(auto-fit, minmax(340px, 1fr)); gap: 16px; }
    .missed { margin: 12px 0; }
    .label { display: flex; justify-content: space-between; gap: 12px; font-size: 14px; }
    .bar { height: 8px; background: var(--mat-sys-surface-container-high); border-radius: 4px; margin: 4px 0; overflow: hidden; }
    .bar div { height: 100%; background: #e53935; }
    .small { font-size: 12px; }
    h2 { font: var(--mat-sys-title-medium); margin-top: 28px; }
    .clickable { cursor: pointer; }
  `,
})
export class DashboardPage {
  /** ?quizId=... quand on arrive depuis "Mes quiz". */
  readonly quizId = input<string>();

  private readonly quizApi = inject(QuizApi);
  private readonly attemptApi = inject(AttemptApi);

  protected readonly published = signal<QuizSummary[]>([]);
  protected readonly selected = signal<number | null>(null);
  protected readonly stats = signal<QuizStats | null>(null);
  protected readonly overview = signal<Overview[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal('');
  protected readonly columns = ['title', 'attempts', 'average'];

  constructor() {
    this.quizApi.mine().subscribe((list) => {
      const published = list.filter((q) => q.status === 'PUBLISHED');
      this.published.set(published);
      this.selected.set(this.quizId() ? +this.quizId()! : published[0]?.id ?? null);
      if (published.length) this.attemptApi.overview(published.map((q) => q.id)).subscribe((o) => this.overview.set(o));
    });
    // Rechargement des statistiques à chaque changement de quiz sélectionné.
    effect(() => {
      const id = this.selected();
      if (id) untracked(() => this.loadStats(id));
    });
  }

  protected titleOf(quizId: string): string {
    return this.published().find((q) => q.id === +quizId)?.title ?? '';
  }

  private loadStats(quizId: number): void {
    this.loading.set(true);
    this.error.set('');
    this.attemptApi.stats(quizId).subscribe({
      next: (s) => { this.stats.set(s); this.loading.set(false); },
      error: (e) => { this.error.set(errorMessage(e)); this.loading.set(false); },
    });
  }
}
