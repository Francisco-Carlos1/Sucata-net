import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { StockListComponent } from './stock-list/stock-list.component';

@NgModule({
  declarations: [StockListComponent],
  imports: [
    CommonModule,
    FormsModule,
    RouterModule.forChild([{ path: '', component: StockListComponent }]) // também habilita routerLink
  ]
})
export class StockModule {}
