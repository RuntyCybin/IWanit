import { ref } from 'vue'
import router from './router'

// Safari throws "SecurityError: The operation is insecure" on any
// localStorage access when the user has "Block all cookies" enabled, and
// some browsers do the same in certain private-browsing modes. Without this
// guard, that exception happens at module load time and takes the whole app
// down to a blank page before Vue ever mounts.
function safeGetItem(key) {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

function safeSetItem(key, value) {
  try {
    localStorage.setItem(key, value)
  } catch {
    // Storage unavailable: the session just won't persist across reloads.
  }
}

function safeRemoveItem(key) {
  try {
    localStorage.removeItem(key)
  } catch {
    // Nothing to clean up if storage was never writable.
  }
}

export const token = ref(safeGetItem('token'))
export const userId = ref(safeGetItem('userId'))
export const role = ref(safeGetItem('role'))
export const avatarUrl = ref(safeGetItem('avatarUrl'))
export const email = ref(safeGetItem('email'))
export const name = ref(safeGetItem('name'))
export const phoneNumber = ref(safeGetItem('phoneNumber'))
export const buyerId = ref(safeGetItem('buyerId'))
export const sellerId = ref(safeGetItem('sellerId'))
export const country = ref(safeGetItem('country'))
export const cp = ref(safeGetItem('cp'))
export const address = ref(safeGetItem('address'))
export const iban = ref(safeGetItem('iban'))
export const paypal = ref(safeGetItem('paypal'))

export function setToken(value) {
  token.value = value
  safeSetItem('token', value)
}

export function setUserId(value) {
  userId.value = value
  safeSetItem('userId', value)
}

export function setRole(value) {
  role.value = value
  safeSetItem('role', value)
}

export function setAvatarUrl(value) {
  avatarUrl.value = value
  safeSetItem('avatarUrl', value)
}

export function setEmail(value) {
  email.value = value
  safeSetItem('email', value)
}

export function setName(value) {
  name.value = value
  safeSetItem('name', value)
}

export function setPhoneNumber(value) {
  phoneNumber.value = value
  safeSetItem('phoneNumber', value)
}

export function setBuyerId(value) {
  buyerId.value = value
  safeSetItem('buyerId', value)
}

export function setSellerId(value) {
  sellerId.value = value
  safeSetItem('sellerId', value)
}

export function setCountry(value) {
  country.value = value
  safeSetItem('country', value)
}

export function setCp(value) {
  cp.value = value
  safeSetItem('cp', value)
}

export function setAddress(value) {
  address.value = value
  safeSetItem('address', value)
}

export function setIban(value) {
  iban.value = value
  safeSetItem('iban', value)
}

export function setPaypal(value) {
  paypal.value = value
  safeSetItem('paypal', value)
}

export function logout() {
  token.value = null
  userId.value = null
  role.value = null
  avatarUrl.value = null
  email.value = null
  name.value = null
  phoneNumber.value = null
  buyerId.value = null
  sellerId.value = null
  country.value = null
  cp.value = null
  address.value = null
  iban.value = null
  paypal.value = null
  safeRemoveItem('token')
  safeRemoveItem('userId')
  safeRemoveItem('role')
  safeRemoveItem('avatarUrl')
  safeRemoveItem('email')
  safeRemoveItem('name')
  safeRemoveItem('phoneNumber')
  safeRemoveItem('buyerId')
  safeRemoveItem('sellerId')
  safeRemoveItem('country')
  safeRemoveItem('cp')
  safeRemoveItem('address')
  safeRemoveItem('iban')
  safeRemoveItem('paypal')
  router.push({ name: 'login' })
}

// Keeps every open tab in sync: if the session is cleared anywhere (logout
// in another tab, devtools, expiry cleanup), this tab drops straight to
// /login instead of sitting on a page it no longer has access to.
window.addEventListener('storage', (event) => {
  if (event.key === 'token' && !event.newValue) {
    token.value = null
    userId.value = null
    role.value = null
    avatarUrl.value = null
    email.value = null
    name.value = null
    phoneNumber.value = null
    buyerId.value = null
    sellerId.value = null
    country.value = null
    cp.value = null
    address.value = null
    iban.value = null
    paypal.value = null
    router.push({ name: 'login' })
  }
})
