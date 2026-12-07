import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { Api, errorMessage } from '../../core/api';
import { AuthService } from '../../core/auth';
import { Course } from '../../core/models';

/** [FRONTEND - page enseignant] Mes cours : dépôt d'un PDF (+ image de couverture), puis génération d'un quiz. */
@Component({
  selector: 'app-courses-page',
  imports: [FormsModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule, MatProgressBarModule, RouterLink],
  template: `
    <header class="page-header">
      <div><h1>Mes cours</h1><p>Déposez un cours au format PDF, puis demandez à l'IA d'en tirer un quiz.</p></div>
      @if (!showForm()) { <button mat-flat-button (click)="formOpen.set(true)"><mat-icon>add</mat-icon> Nouveau cours</button> }
    </header>

    @if (showForm()) {
      <form class="card stack upload" (ngSubmit)="upload()">
        <h2>Déposer un nouveau cours</h2>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Titre du cours</mat-label>
          <input matInput name="title" [(ngModel)]="title" />
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Description (facultatif)</mat-label>
          <textarea matInput rows="2" name="description" [(ngModel)]="description"></textarea>
        </mat-form-field>
        <div class="row">
          <label class="file-drop" [class.chosen]="pdf()">
            <mat-icon>picture_as_pdf</mat-icon>{{ pdf()?.name ?? 'Choisir le PDF du cours (10 Mo max)' }}
            <input type="file" accept="application/pdf" hidden (change)="pdf.set(fileOf($event))" />
          </label>
          <label class="file-drop" [class.chosen]="cover()">
            <mat-icon>image</mat-icon>{{ cover()?.name ?? 'Image de couverture (facultatif)' }}
            <input type="file" accept="image/png,image/jpeg,image/webp" hidden (change)="cover.set(fileOf($event))" />
          </label>
        </div>
        @if (uploading()) { <mat-progress-bar mode="indeterminate" /> }
        <div class="row">
          <span class="spacer"></span>
          @if (list().length) { <button mat-button type="button" (click)="formOpen.set(false)">Annuler</button> }
          <button mat-flat-button type="submit" [disabled]="!title().trim() || !pdf() || uploading()">
            <mat-icon>cloud_upload</mat-icon> Déposer le cours
          </button>
        </div>
      </form>
    }

    <div class="grid">
      @for (c of list(); track c.id) {
        <article class="card lift course">
          <div class="cover" [style.background-image]="c.coverUrl ? 'url(' + c.coverUrl + ')' : null"></div>
          <div class="body">
            <h3>{{ c.title }}</h3>
            <p class="muted small">{{ c.description }}</p>
            <span class="chip"><mat-icon>description</mat-icon>{{ c.pageCount }} page(s)</span>
          </div>
          <div class="row actions">
            <button mat-button (click)="openPdf(c)"><mat-icon>visibility</mat-icon> PDF</button>
            <span class="spacer"></span>
            <a mat-flat-button routerLink="/teacher/quizzes" [queryParams]="{ courseId: c.id }"><mat-icon>auto_awesome</mat-icon> Générer un quiz</a>
          </div>
        </article>
      }
    </div>
  `,
  styles: `
    .upload { margin-bottom: 28px; }
    .upload h2 { font: var(--mat-sys-title-large); font-weight: 600; }
    .course { padding: 0; overflow: hidden; display: flex; flex-direction: column; }
    .cover { height: 130px; background: var(--gradient) center / cover no-repeat; }
    .body { flex: 1; padding: 16px 18px; display: flex; flex-direction: column; align-items: flex-start; gap: 8px; }
    h3 { font: var(--mat-sys-title-medium); font-weight: 600; }
    .actions { padding: 0 12px 14px; }
  `,
})
export class CoursesPage {
  private readonly api = inject(Api);
  private readonly auth = inject(AuthService);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly courses = this.api.myCourses();
  protected readonly list = computed(() => (this.courses.hasValue() ? this.courses.value() : []));

  // Formulaire de dépôt (toujours ouvert tant qu'il n'y a aucun cours).
  protected readonly formOpen = signal(false);
  protected readonly showForm = computed(() => this.formOpen() || (!this.courses.isLoading() && !this.list().length));
  protected readonly title = signal('');
  protected readonly description = signal('');
  protected readonly pdf = signal<File | null>(null);
  protected readonly cover = signal<File | null>(null);
  protected readonly uploading = signal(false);

  protected fileOf(event: Event): File | null {
    return (event.target as HTMLInputElement).files?.[0] ?? null;
  }

  protected upload(): void {
    this.uploading.set(true);
    this.api.createCourse(this.title(), this.description(), this.pdf()!, this.cover()).subscribe({
      next: (course) => {
        this.snackBar.open(`Cours « ${course.title} » déposé (${course.pageCount} pages).`, 'OK', { duration: 4000 });
        this.title.set('');
        this.description.set('');
        this.pdf.set(null);
        this.cover.set(null);
        this.formOpen.set(false);
        this.uploading.set(false);
        this.courses.reload();
      },
      error: (e) => {
        this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 }); // ex. « Aucun texte trouvé dans le PDF »
        this.uploading.set(false);
      },
    });
  }

  /** Le PDF est protégé par le JWT : on le télécharge avec l'en-tête, puis on l'ouvre dans un onglet. */
  protected openPdf(course: Course): void {
    const tab = window.open('', '_blank'); // ouvert tout de suite, sinon le navigateur le bloque
    fetch(course.pdfUrl, { headers: { Authorization: `Bearer ${this.auth.token()}` } })
      .then((response) => response.blob())
      .then((blob) => tab && (tab.location.href = URL.createObjectURL(blob)));
  }
}
