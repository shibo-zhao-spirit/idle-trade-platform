import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '../utils/storage'
import LoginView from '../views/LoginView.vue'
import RegisterView from '../views/RegisterView.vue'
import ProductListView from '../views/ProductListView.vue'
import ProductDetailView from '../views/ProductDetailView.vue'
import ProductPublishView from '../views/ProductPublishView.vue'
import MyProductsView from '../views/MyProductsView.vue'
import OrdersView from '../views/OrdersView.vue'
import BargainsView from '../views/BargainsView.vue'
import WantBuysView from '../views/WantBuysView.vue'
import FavoritesView from '../views/FavoritesView.vue'
import NotificationsView from '../views/NotificationsView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/products' },
    { path: '/login', name: 'login', component: LoginView, meta: { public: true } },
    { path: '/register', name: 'register', component: RegisterView, meta: { public: true } },
    { path: '/products', name: 'products', component: ProductListView },
    { path: '/products/:id', name: 'product-detail', component: ProductDetailView },
    { path: '/publish', name: 'publish', component: ProductPublishView },
    { path: '/my-products', name: 'my-products', component: MyProductsView },
    { path: '/orders', name: 'orders', component: OrdersView },
    { path: '/bargains', name: 'bargains', component: BargainsView },
    { path: '/want-buys', name: 'want-buys', component: WantBuysView },
    { path: '/favorites', name: 'favorites', component: FavoritesView },
    { path: '/notifications', name: 'notifications', component: NotificationsView },
    { path: '/:pathMatch(.*)*', redirect: '/products' }
  ]
})

router.beforeEach((to) => {
  const token = getToken()
  if (!to.meta.public && !token) {
    return {
      path: '/login',
      query: to.fullPath && to.fullPath !== '/' ? { redirect: to.fullPath } : undefined
    }
  }
  if ((to.path === '/login' || to.path === '/register') && token) {
    return '/products'
  }
  return true
})

export default router
