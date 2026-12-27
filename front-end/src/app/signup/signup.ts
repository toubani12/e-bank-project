import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { EbankApi } from '../core/api';
import { errorText } from '../core/error';
import { StartedSignup } from '../core/models';

/** Inscription : identité, code recu dans Telegram, mot de passe. Le signupId reste en memoire dans cette page. */
@Component({
  selector: 'app-signup',
  imports: [FormsModule, DatePipe],
  templateUrl: './signup.html',
  styleUrl: './signup.css',
})
export class Signup {
  private api = inject(EbankApi);

  step = signal<'identity' | 'code' | 'password' | 'done'>('identity');
  started = signal<StartedSignup | null>(null);
  sending = signal(false);
  error = signal('');
  exists = signal(false);

  firstName = '';
  lastName = '';
  phone = '+212 ';
  otp = '';
  password = '';
  confirmation = '';

  start() {
    this.send(this.api.startSignup(this.firstName, this.lastName, this.phone), (s) => {
      this.started.set(s);
      this.step.set('code');
    });
  }

  verify() {
    this.send(this.api.verifySignup(this.started()!.signupId, this.otp), () => this.step.set('password'));
  }

  complete() {
    this.send(this.api.completeSignup(this.started()!.signupId, this.password), () => {
      this.password = this.confirmation = '';
      this.step.set('done');
    });
  }

  restart() {
    this.started.set(null);
    this.otp = this.password = this.confirmation = '';
    this.error.set('');
    this.step.set('identity');
  }

  private send<T>(call: Observable<T>, next: (value: T) => void) {
    this.sending.set(true);
    this.error.set('');
    call.subscribe({
      next: (value) => { this.sending.set(false); next(value); },
      error: (e: HttpErrorResponse) => {
        this.sending.set(false);
        this.exists.set(e.status === 409);
        this.error.set(errorText(e));
      },
    });
  }
}
