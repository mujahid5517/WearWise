-- WearWise community photo policies.
-- Project assumptions:
--   Supabase bucket: community-posts (public downloads are intended by the app)
--   Firebase project ID: wearwise-37b7c
-- Run in Supabase Dashboard > SQL Editor after adding this Firebase project under
-- Authentication > Third-party Auth. Re-running this script replaces only the
-- named WearWise policies.
--
-- Firebase ID tokens normally use the Postgres "anon" role unless a trusted
-- server adds role='authenticated'. These policies support both roles but still
-- require this Firebase project's issuer/audience and the signed-in UID folder.

drop policy if exists "wearwise_community_firebase_upload_own_folder"
  on storage.objects;

create policy "wearwise_community_firebase_upload_own_folder"
  on storage.objects
  as permissive
  for insert
  to anon, authenticated
  with check (
    bucket_id = 'community-posts'
    and (select auth.jwt() ->> 'iss') =
      'https://securetoken.google.com/wearwise-37b7c'
    and (select auth.jwt() ->> 'aud') = 'wearwise-37b7c'
    and nullif((select auth.jwt() ->> 'sub'), '') is not null
    and (storage.foldername(name))[1] = (select auth.jwt() ->> 'sub')
  );

drop policy if exists "wearwise_community_firebase_select_own_folder"
  on storage.objects;

create policy "wearwise_community_firebase_select_own_folder"
  on storage.objects
  as permissive
  for select
  to anon, authenticated
  using (
    bucket_id = 'community-posts'
    and (select auth.jwt() ->> 'iss') =
      'https://securetoken.google.com/wearwise-37b7c'
    and (select auth.jwt() ->> 'aud') = 'wearwise-37b7c'
    and nullif((select auth.jwt() ->> 'sub'), '') is not null
    and (storage.foldername(name))[1] = (select auth.jwt() ->> 'sub')
  );

drop policy if exists "wearwise_community_firebase_delete_own_folder"
  on storage.objects;

create policy "wearwise_community_firebase_delete_own_folder"
  on storage.objects
  as permissive
  for delete
  to anon, authenticated
  using (
    bucket_id = 'community-posts'
    and (select auth.jwt() ->> 'iss') =
      'https://securetoken.google.com/wearwise-37b7c'
    and (select auth.jwt() ->> 'aud') = 'wearwise-37b7c'
    and nullif((select auth.jwt() ->> 'sub'), '') is not null
    and (storage.foldername(name))[1] = (select auth.jwt() ->> 'sub')
  );
