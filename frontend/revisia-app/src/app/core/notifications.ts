import { inject, Injectable, signal } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router } from '@angular/router';
import { Subscription, timer } from 'rxjs';
import { Api } from './api';
import { QuizSummary } from './models';

/**
 * [FRONTEND] Écoute le flux SSE de quiz-service tant qu'un enseignant est connecté.
 * Quand un brouillon est prêt (ou en échec) : notification + signal `lastUpdate`
 * (la page « Mes quiz » le lit et se met à jour toute seule).
 */
@Injectable({ providedIn: 'root' })
export class TeacherNotifications {
  private readonly api = inject(Api);
  private readonly snackBar = inject(MatSnackBar);
  private readonly router = inject(Router);
  private subscription?: Subscription;

  readonly lastUpdate = signal<QuizSummary | null>(null);

  start(): void {
    if (this.subscription) return;
    this.subscription = this.api.quizEvents().subscribe({
      next: (e) => {
        if (e.event === 'quiz-status') this.notify(JSON.parse(e.data));
      },
      // Connexion coupée (redémarrage d'un service...) : on se reconnecte après 5 s.
      error: () => this.reconnect(),
      complete: () => this.reconnect(),
    });
  }

  stop(): void {
    this.subscription?.unsubscribe();
    this.subscription = undefined;
  }

  private notify(quiz: QuizSummary): void {
    this.lastUpdate.set(quiz);
    if (quiz.status === 'DRAFT') {
      this.snackBar.open(`Brouillon prêt : « ${quiz.title} » (${quiz.questionCount} questions)`, 'Relire', { duration: 10000 })
        .onAction().subscribe(() => this.router.navigate(['/teacher/quizzes', quiz.id, 'review']));
    } else if (quiz.status === 'FAILED') {
      this.snackBar.open(`Échec de la génération : ${quiz.failureReason ?? ''}`, 'OK', { duration: 10000 });
    }
  }

  private reconnect(): void {
    this.subscription = undefined;
    timer(5000).subscribe(() => this.start());
  }
}
