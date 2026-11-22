import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router, RouterLink } from '@angular/router';
import { QuizApi } from '../../core/api';
import { errorMessage } from '../../core/auth.interceptor';
import { DIFFICULTY_LABELS, QuestionInput, TeacherQuestion, TeacherQuiz } from '../../core/models';
import { QuestionEditorComponent } from '../../shared/components/question-editor.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

/**
 * [FRONTEND - page enseignant] Relecture d'un brouillon (GraphQL) : corriger, supprimer, ajouter des questions,
 * puis PUBLIER. C'est ici que s'applique « l'IA propose, l'enseignant décide ».
 */
@Component({
  selector: 'app-review-page',
  imports: [MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule, MatProgressBarModule, RouterLink,
    QuestionEditorComponent, StatusBadgeComponent],
  template: `
    @if (quiz(); as q) {
      <div class="page-header">
        <div class="title">
          <mat-form-field appearance="outline" subscriptSizing="dynamic" class="title-field">
            <mat-label>Titre du quiz</mat-label>
            <input matInput [value]="q.title" [readonly]="!editable()" (change)="rename($any($event.target).value)" />
          </mat-form-field>
          <p><app-status-badge [status]="q.status" /> &nbsp; {{ labels[q.difficulty] }} · {{ q.questions.length }} questions
             · <span class="muted">{{ aiCount() }} proposée(s) par l'IA</span></p>
        </div>
        @if (editable()) {
          <button mat-flat-button (click)="publish()" [disabled]="!q.questions.length || busy()">
            <mat-icon>publish</mat-icon> Publier pour les étudiants
          </button>
        }
      </div>
      @if (!editable()) {
        <p class="notice"><mat-icon inline>lock</mat-icon> Ce quiz n'est plus un brouillon : il ne peut plus être modifié.</p>
      } @else {
        <p class="notice"><mat-icon inline>info</mat-icon> Vérifiez chaque question proposée par l'IA : énoncé, bonne réponse et explication.</p>
      }
      @if (busy()) { <mat-progress-bar mode="indeterminate" /> }

      @for (question of q.questions; track question.id; let i = $index) {
        <app-question-editor [question]="question" [index]="i + 1"
          (save)="update(question, $event)" (remove)="removeQuestion(question)" (imageSelected)="uploadImage(question, $event)" />
      }
      @if (editable()) {
        <h2>Ajouter une question</h2>
        <app-question-editor (save)="add($event)" />
      }
      <a mat-stroked-button routerLink="/teacher/quizzes"><mat-icon>arrow_back</mat-icon> Mes quiz</a>
    } @else if (error()) {
      <div class="empty"><mat-icon>error</mat-icon><p>{{ error() }}</p></div>
    } @else {
      <mat-progress-bar mode="indeterminate" />
    }
  `,
  styles: `
    .title { flex: 1; } .title-field { width: 100%; max-width: 640px; }
    .title p { display: flex; align-items: center; gap: 4px; flex-wrap: wrap; }
    .notice { background: var(--mat-sys-surface-container); padding: 10px 14px; border-radius: 8px; }
    h2 { font: var(--mat-sys-title-medium); margin-top: 28px; }
  `,
})
export class ReviewPage implements OnInit {
  readonly id = input.required<string>();

  private readonly quizApi = inject(QuizApi);
  private readonly snackBar = inject(MatSnackBar);
  private readonly router = inject(Router);

  protected readonly labels = DIFFICULTY_LABELS;
  protected readonly quiz = signal<TeacherQuiz | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  protected readonly editable = computed(() => this.quiz()?.status === 'DRAFT');
  protected readonly aiCount = computed(() => this.quiz()?.questions.filter((q) => q.aiGenerated).length ?? 0);

  ngOnInit(): void {
    this.quizApi.review(this.id()).subscribe({
      next: (q) => this.quiz.set(q),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  protected update(question: TeacherQuestion, input: QuestionInput): void {
    this.call(this.quizApi.updateQuestion(question.id, input), (saved) => {
      this.replace(saved);
      this.toast('Question enregistrée.');
    });
  }

  protected add(input: QuestionInput): void {
    this.call(this.quizApi.addQuestion(this.quiz()!.id, input), (created) => {
      this.quiz.update((q) => q && { ...q, questions: [...q.questions, created] });
      this.toast('Question ajoutée.');
    });
  }

  protected removeQuestion(question: TeacherQuestion): void {
    if (!confirm('Supprimer cette question ?')) return;
    this.call(this.quizApi.deleteQuestion(question.id), () =>
      this.quiz.update((q) => q && { ...q, questions: q.questions.filter((x) => x.id !== question.id) }));
  }

  protected uploadImage(question: TeacherQuestion, file: File): void {
    this.call(this.quizApi.uploadQuestionImage(question.id, file), (saved) => this.replace({ ...saved, id: String(saved.id) }));
  }

  protected rename(title: string): void {
    if (title.trim()) this.call(this.quizApi.rename(this.quiz()!.id, title), (t) => this.quiz.update((q) => q && { ...q, title: t }));
  }

  protected publish(): void {
    if (!confirm('Publier ce quiz ? Il deviendra visible par tous les étudiants et ne sera plus modifiable.')) return;
    this.call(this.quizApi.publish(this.quiz()!.id), () => {
      this.toast('Quiz publié : les étudiants peuvent maintenant le passer.');
      this.router.navigateByUrl('/teacher/quizzes');
    });
  }

  private replace(saved: TeacherQuestion): void {
    this.quiz.update((q) => q && { ...q, questions: q.questions.map((x) => (x.id === saved.id ? saved : x)) });
  }

  private call<T>(request: import('rxjs').Observable<T>, onSuccess: (value: T) => void): void {
    this.busy.set(true);
    request.subscribe({
      next: (v) => { onSuccess(v); this.busy.set(false); },
      error: (e) => { this.toast(errorMessage(e)); this.busy.set(false); },
    });
  }

  private toast(message: string): void {
    this.snackBar.open(message, 'OK', { duration: 4000 });
  }
}
