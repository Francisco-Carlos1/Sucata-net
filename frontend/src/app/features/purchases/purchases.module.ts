import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { PurchaseListComponent } from './purchase-list/purchase-list.component';
import { PurchaseFormComponent } from './purchase-form/purchase-form.component';
import { PurchaseDetailComponent } from './purchase-detail/purchase-detail.component';

@NgModule({
  declarations: [PurchaseListComponent, PurchaseFormComponent, PurchaseDetailComponent],
  imports: [
    CommonModule,
    FormsModule,
    RouterModule.forChild([
      { path: '', component: PurchaseListComponent },
      { path: 'nova', component: PurchaseFormComponent },
      { path: ':id', component: PurchaseDetailComponent }
    ])
  ]
})
export class PurchasesModule {}
