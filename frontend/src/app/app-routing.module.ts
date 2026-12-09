import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { AuthGuard } from './core/auth.guard';

const routes: Routes = [
  { path: 'login', loadChildren: () => import('./features/auth/auth.module').then(m => m.AuthModule) },
  {
    path: '',
    canActivate: [AuthGuard],
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      { path: 'dashboard', loadChildren: () => import('./features/dashboard/dashboard.module').then(m => m.DashboardModule) },
      { path: 'compras', loadChildren: () => import('./features/purchases/purchases.module').then(m => m.PurchasesModule) },
      { path: 'coletas', loadChildren: () => import('./features/collections/collections.module').then(m => m.CollectionsModule) },
      { path: 'estoque', loadChildren: () => import('./features/stock/stock.module').then(m => m.StockModule) },
      { path: 'historico', loadChildren: () => import('./features/movements/movements.module').then(m => m.MovementsModule) },
      { path: 'materiais', loadChildren: () => import('./features/materials/materials.module').then(m => m.MaterialsModule) },
      { path: 'usuarios', loadChildren: () => import('./features/users/users.module').then(m => m.UsersModule) },
      { path: 'conta', loadChildren: () => import('./features/account/account.module').then(m => m.AccountModule) },
      { path: 'relatorios', loadChildren: () => import('./features/reports/reports.module').then(m => m.ReportsModule) },
    ]
  },
  { path: '**', redirectTo: 'dashboard' }
];

@NgModule({
  imports: [RouterModule.forRoot(routes)],
  exports: [RouterModule]
})
export class AppRoutingModule {}
