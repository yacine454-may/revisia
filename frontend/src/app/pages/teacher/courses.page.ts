import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router } from '@angular/router';
import { CourseApi } from '../../core/api';
import { errorMessage } from '../../core/auth.interceptor';
import { AuthService } from '../../core/auth.service';
import { Course } from '../../core/models';

/** [FRONTEND - page enseignant] Mes cours : dépôt d'un PDF (+ image de couverture) puis génération d'un quiz. */
@Component({
  selector: 'app-courses-page',
  imports: [ReactiveFormsModule, MatCardModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule,
    MatExpansionModule, MatProgressBarModule],
  template: `
    <div class="page-header">
      <div><h1>Mes cours</h1><p>Déposez un cours au format PDF, puis demandez à l'IA d'en tirer un quiz.</p></div>
    </div>

    <mat-expansion-panel class="upload" [expanded]="courses().length === 0">
      <mat-expansion-panel-header><mat-panel-title><mat-icon>upload_file</mat-icon>&nbsp;Déposer un nouveau cours</mat-panel-title></mat-expansion-panel-header>
      <form [formGroup]="form" (ngSubmit)="upload()" class="form">
        <mat-form-field appearance="outline">
          <mat-label>Titre du cours</mat-label>
          <input matInput formControlName="title" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Description (facultatif)</mat-label>
          <textarea matInput rows="2" formControlName="description"></textarea>
        </mat-form-field>
        <div class="files">
          <label class="file" [class.chosen]="pdf()">
            <mat-icon>picture_as_pdf</mat-icon>
            <span>{{ pdf()?.name ?? 'Choisir le PDF du cours (10 Mo max)' }}</span>
            <input type="file" accept="application/pdf" hidden (change)="pdf.set(file($event))" />
          </label>
          <label class="file" [class.chosen]="cover()">
            <mat-icon>image</mat-icon>
            <span>{{ cover()?.name ?? 'Image de couverture (facultatif)' }}</span>
            <input type="file" accept="image/png,image/jpeg,image/webp" hidden (change)="cover.set(file($event))" />
          </label>
        </div>
        @if (uploading()) { <mat-progress-bar mode="indeterminate" /> }
        <button mat-flat-button type="submit" [disabled]="form.invalid || !pdf() || uploading()">
          <mat-icon>cloud_upload</mat-icon> Déposer le cours
        </button>
      </form>
    </mat-expansion-panel>

    <div class="grid">
      @for (c of courses(); track c.id) {
        <mat-card appearance="outlined" class="course">
          <div class="cover" [style.background-image]="c.coverUrl ? 'url(' + c.coverUrl + ')' : null"></div>
          <mat-card-content>
            <h3>{{ c.title }}</h3>
            <p class="muted">{{ c.description }}</p>
            <p class="muted small"><mat-icon inline>description</mat-icon> {{ c.pageCount }} page(s)</p>
          </mat-card-content>
          <mat-card-actions align="end">
            <a mat-button [href]="c.pdfUrl" target="_blank" (click)="openPdf($event, c)"><mat-icon>visibility</mat-icon> PDF</a>
            <button mat-flat-button (click)="generate(c)"><mat-icon>auto_awesome</mat-icon> Générer un quiz</button>
          </mat-card-actions>
        </mat-card>
      }
    </div>
  `,
  styles: `
    .upload { margin-bottom: 24px; }
    .form { display: flex; flex-direction: column; gap: 4px; }
    .files { display: flex; gap: 12px; flex-wrap: wrap; margin-bottom: 12px; }
    .file { flex: 1; min-width: 220px; display: flex; align-items: center; gap: 8px; padding: 14px; cursor: pointer;
            border: 2px dashed var(--mat-sys-outline-variant); border-radius: 8px; }
    .file.chosen { border-style: solid; border-color: var(--mat-sys-primary); }
    .course { overflow: hidden; display: flex; flex-direction: column; }
    .course mat-card-content { flex: 1; }
    .cover { height: 120px; background: var(--mat-sys-primary-container) center/cover no-repeat; }
    h3 { margin: 12px 0 4px; }
    .small { font-size: 13px; }
  `,
})
export class CoursesPage {
  private readonly courseApi = inject(CourseApi);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);
  private readonly auth = inject(AuthService);

  protected readonly courses = signal<Course[]>([]);
  protected readonly pdf = signal<File | null>(null);
  protected readonly cover = signal<File | null>(null);
  protected readonly uploading = signal(false);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    title: ['', Validators.required],
    description: [''],
  });

  constructor() {
    this.load();
  }

  protected file(event: Event): File | null {
    return (event.target as HTMLInputElement).files?.[0] ?? null;
  }

  protected upload(): void {
    const { title, description } = this.form.getRawValue();
    this.uploading.set(true);
    this.courseApi.create(title, description, this.pdf()!, this.cover()).subscribe({
      next: (course) => {
        this.snackBar.open(`Cours « ${course.title} » déposé (${course.pageCount} pages).`, 'OK', { duration: 4000 });
        this.form.reset();
        this.pdf.set(null);
        this.cover.set(null);
        this.uploading.set(false);
        this.load();
      },
      error: (e) => {
        this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 });
        this.uploading.set(false);
      },
    });
  }

  protected generate(course: Course): void {
    this.router.navigate(['/teacher/quizzes'], { queryParams: { courseId: course.id } });
  }

  /** Le PDF est protégé par le JWT : on le télécharge avec HttpClient puis on l'ouvre dans un onglet. */
  protected openPdf(event: Event, course: Course): void {
    event.preventDefault();
    const tab = window.open('', '_blank');
    fetch(course.pdfUrl, { headers: { Authorization: `Bearer ${this.auth.token()}` } })
      .then((r) => r.blob())
      .then((blob) => { if (tab) tab.location.href = URL.createObjectURL(blob); });
  }

  private load(): void {
    this.courseApi.mine().subscribe((list) => this.courses.set(list));
  }
}
