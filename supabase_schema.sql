-- ============================================================================
-- AF Mir Typerboard - Supabase SQL Schema & Row Level Security (RLS)
-- Owner: Ateeq Rahman
-- Run this script in your Supabase Dashboard -> SQL Editor.
-- Uses ONLY Publishable/Anon key on the Android client (NEVER Service Role Key).
-- ============================================================================

-- 1. Profiles Table
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    email TEXT NOT NULL,
    is_admin BOOLEAN NOT NULL DEFAULT FALSE,
    is_pro BOOLEAN NOT NULL DEFAULT FALSE,
    is_blocked BOOLEAN NOT NULL DEFAULT FALSE,
    plan TEXT NOT NULL DEFAULT 'NONE', -- 'NONE' | '1_MOBILE' | '4_MOBILE'
    max_devices INTEGER NOT NULL DEFAULT 1,
    pro_expires_at TIMESTAMPTZ,
    password_reset_requested_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Payments Table
CREATE TABLE IF NOT EXISTS public.payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    user_email TEXT NOT NULL,
    plan TEXT NOT NULL CHECK (plan IN ('1_MOBILE', '4_MOBILE')),
    amount INTEGER NOT NULL CHECK (amount IN (1500, 5000)),
    payment_method TEXT NOT NULL DEFAULT 'JazzCash',
    sender_number TEXT NOT NULL,
    trx_id TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'approved', 'rejected')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Registered User Devices Table (Enforces 1 Mobile / 4 Mobile Device Lock)
CREATE TABLE IF NOT EXISTS public.user_devices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    device_id TEXT NOT NULL,
    device_name TEXT NOT NULL DEFAULT 'Android Device',
    last_active_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, device_id)
);

-- 4. Enable Row Level Security (RLS) on ALL tables
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_devices ENABLE ROW LEVEL SECURITY;

-- 5. Helper function: Check if current authenticated user is Admin
CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS BOOLEAN
LANGUAGE SQL
SECURITY DEFINER
STABLE
SET search_path = public
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.profiles
    WHERE id = auth.uid() AND is_admin = TRUE
  );
$$;

-- 6. Trigger to auto-create profile row on new auth.users signup
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
  INSERT INTO public.profiles (id, email)
  VALUES (NEW.id, COALESCE(NEW.email, ''))
  ON CONFLICT (id) DO UPDATE SET email = EXCLUDED.email;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
  AFTER INSERT ON auth.users
  FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- 7. Trigger to prevent non-admins from escalating is_admin / is_pro / is_blocked / max_devices
CREATE OR REPLACE FUNCTION public.protect_profile_privileged_columns()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
  IF NOT public.is_admin() THEN
    NEW.is_admin := OLD.is_admin;
    NEW.is_pro := OLD.is_pro;
    NEW.is_blocked := OLD.is_blocked;
    NEW.plan := OLD.plan;
    NEW.max_devices := OLD.max_devices;
    NEW.pro_expires_at := OLD.pro_expires_at;
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS protect_profile_columns_trigger ON public.profiles;
CREATE TRIGGER protect_profile_columns_trigger
  BEFORE UPDATE ON public.profiles
  FOR EACH ROW EXECUTE FUNCTION public.protect_profile_privileged_columns();

-- 8. RLS Policies for profiles
DROP POLICY IF EXISTS "Users can view own profile or admin views all" ON public.profiles;
CREATE POLICY "Users can view own profile or admin views all"
  ON public.profiles FOR SELECT
  USING (auth.uid() = id OR public.is_admin());

DROP POLICY IF EXISTS "Users can insert own profile" ON public.profiles;
CREATE POLICY "Users can insert own profile"
  ON public.profiles FOR INSERT
  WITH CHECK (auth.uid() = id AND is_admin = FALSE AND is_pro = FALSE AND is_blocked = FALSE);

DROP POLICY IF EXISTS "Users can update own safe fields or admin updates all" ON public.profiles;
CREATE POLICY "Users can update own safe fields or admin updates all"
  ON public.profiles FOR UPDATE
  USING (auth.uid() = id OR public.is_admin())
  WITH CHECK (auth.uid() = id OR public.is_admin());

-- 9. RLS Policies for payments
DROP POLICY IF EXISTS "Users view own payments or admin views all" ON public.payments;
CREATE POLICY "Users view own payments or admin views all"
  ON public.payments FOR SELECT
  USING (auth.uid() = user_id OR public.is_admin());

DROP POLICY IF EXISTS "Users can submit pending payments" ON public.payments;
CREATE POLICY "Users can submit pending payments"
  ON public.payments FOR INSERT
  WITH CHECK (auth.uid() = user_id AND status = 'pending');

DROP POLICY IF EXISTS "Admin can update payment status" ON public.payments;
CREATE POLICY "Admin can update payment status"
  ON public.payments FOR UPDATE
  USING (public.is_admin())
  WITH CHECK (public.is_admin());

-- 10. RLS Policies for user_devices
DROP POLICY IF EXISTS "Users view own devices or admin views all" ON public.user_devices;
CREATE POLICY "Users view own devices or admin views all"
  ON public.user_devices FOR SELECT
  USING (auth.uid() = user_id OR public.is_admin());

DROP POLICY IF EXISTS "Users delete own devices on logout or admin deletes any" ON public.user_devices;
CREATE POLICY "Users delete own devices on logout or admin deletes any"
  ON public.user_devices FOR DELETE
  USING (auth.uid() = user_id OR public.is_admin());

-- 11. Atomic Device Lock RPC (Checks 1 Mobile / 4 Mobile limit cleanly on server)
CREATE OR REPLACE FUNCTION public.register_user_device(
  p_device_id TEXT,
  p_device_name TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid UUID := auth.uid();
  v_profile public.profiles%ROWTYPE;
  v_existing_count INTEGER;
  v_already_registered BOOLEAN;
BEGIN
  IF v_uid IS NULL THEN
    RETURN jsonb_build_object('allowed', false, 'reason', 'NOT_AUTHENTICATED', 'message', 'Please login again.');
  END IF;

  SELECT * INTO v_profile FROM public.profiles WHERE id = v_uid;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('allowed', false, 'reason', 'NO_PROFILE', 'message', 'Account profile not found.');
  END IF;

  IF v_profile.is_blocked THEN
    RETURN jsonb_build_object('allowed', false, 'reason', 'USER_BLOCKED', 'message', 'Aapka account Admin ne BLOCK kar diya hai.');
  END IF;

  IF NOT v_profile.is_pro THEN
    RETURN jsonb_build_object('allowed', true, 'reason', 'PAYMENT_REQUIRED', 'message', 'Payment required');
  END IF;

  SELECT EXISTS(
    SELECT 1 FROM public.user_devices WHERE user_id = v_uid AND device_id = p_device_id
  ) INTO v_already_registered;

  IF v_already_registered THEN
    UPDATE public.user_devices
    SET last_active_at = NOW(), device_name = p_device_name
    WHERE user_id = v_uid AND device_id = p_device_id;
    RETURN jsonb_build_object('allowed', true, 'reason', 'OK', 'message', 'Device verified');
  END IF;

  SELECT COUNT(*) INTO v_existing_count FROM public.user_devices WHERE user_id = v_uid;

  IF v_existing_count >= v_profile.max_devices THEN
    RETURN jsonb_build_object(
      'allowed', false,
      'reason', 'DEVICE_LIMIT_REACHED',
      'max_devices', v_profile.max_devices,
      'message', format('Ye Account pehle se %s Mobile me open hai', v_profile.max_devices)
    );
  END IF;

  INSERT INTO public.user_devices (user_id, device_id, device_name)
  VALUES (v_uid, p_device_id, p_device_name);

  RETURN jsonb_build_object('allowed', true, 'reason', 'OK', 'message', 'Device registered');
END;
$$;

-- 12. Admin RPC: Approve or Reject Payment atomically
CREATE OR REPLACE FUNCTION public.admin_process_payment(
  p_payment_id UUID,
  p_action TEXT -- 'approve' | 'reject'
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_payment public.payments%ROWTYPE;
  v_max_devices INTEGER;
BEGIN
  IF NOT public.is_admin() THEN
    RAISE EXCEPTION 'Unauthorized: Admin access required';
  END IF;

  SELECT * INTO v_payment FROM public.payments WHERE id = p_payment_id;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('success', false, 'message', 'Payment not found');
  END IF;

  IF p_action = 'approve' THEN
    v_max_devices := CASE WHEN v_payment.plan = '4_MOBILE' THEN 4 ELSE 1 END;

    UPDATE public.payments SET status = 'approved' WHERE id = p_payment_id;

    UPDATE public.profiles
    SET is_pro = TRUE,
        is_blocked = FALSE,
        plan = v_payment.plan,
        max_devices = v_max_devices,
        pro_expires_at = NOW() + INTERVAL '99999 days'
    WHERE id = v_payment.user_id;

    RETURN jsonb_build_object('success', true, 'message', 'Approved and PRO activated');
  ELSIF p_action = 'reject' THEN
    UPDATE public.payments SET status = 'rejected' WHERE id = p_payment_id;
    RETURN jsonb_build_object('success', true, 'message', 'Payment rejected');
  ELSE
    RETURN jsonb_build_object('success', false, 'message', 'Invalid action');
  END IF;
END;
$$;

-- ============================================================================
-- TO MAKE YOUR ADMIN ACCOUNT (Run once after signing up with your admin email):
-- UPDATE public.profiles SET is_admin = TRUE, is_pro = TRUE, plan = '4_MOBILE', max_devices = 4 WHERE email = 'YOUR_ADMIN_EMAIL@example.com';
-- ============================================================================
