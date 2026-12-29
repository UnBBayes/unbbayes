# Show a network to your class

You show a network on your screen, and every student follows it on theirs: first only watching, later working in
it with you. This tutorial takes about ten minutes. Since 1.3.0, one switch lets the class only watch.

**Coming in Web 1.3.0, which isn't published yet.** Until then, the switch of section 4 isn't there.

*Em português: [Mostre uma rede à sua turma](../pt/tutorial-web-turma.md).*

You need a web editor with sign-in: its top bar has a **Sign in** button, as at <https://web.unbbayes.org>. Only an
account can share a network. Your students don't need one. For a server of your own, see
[sign-in on your own server](../developer/web-hosting.md#sign-in-on-your-own-server).

## 1. Make a link to watch

1. Click **Sign in**, and sign in.
2. On the start page, open the **Gallery** tab and click **Chest clinic (Asia)**. You get a copy of your own, saved in
   your account. A network that you built or opened from a file works the same way.
3. Click **Share** in the top bar. Leave **Can view** as it is, click **New link**, then **Copy**. Copy it now: the link
   is shown only this once.

   ![The Share dialog with a new link to view](../assets/tutorials/web-class/1-share.png#only-light)
   ![The Share dialog with a new link to view](../assets/tutorials/web-class/1-share-dark.png#only-dark)

4. Send the link to the class.

Whoever has the link can open the network, without signing in. Send it only to the people you mean.

## 2. The class watches

1. Each student opens the link. The top bar says **View only**.
2. On your screen, click **yes** on the card of X, the X-ray. Every student sees it at once, with the new numbers:
   lung cancer (L) rises from 5.5% to 48.9%.

   ![A student's screen: View only, with the teacher's evidence on X](../assets/tutorials/web-class/2-watching.png#only-light)
   ![A student's screen: View only, with the teacher's evidence on X](../assets/tutorials/web-class/2-watching-dark.png#only-dark)

Students see what you do, but can't change the network or enter evidence.

## 3. A student tries something alone

1. The student clicks **View only** at the top, and then **Open a copy**.

   ![The View only button and Open a copy](../assets/tutorials/web-class/3-open-a-copy.png#only-light)
   ![The View only button and Open a copy](../assets/tutorials/web-class/3-open-a-copy-dark.png#only-dark)

2. The copy is theirs, and starts without evidence. They click **yes** on X and on S (smoker): L is now 64.6%.
   Your network stays as it was.

   ![A student's own copy with evidence on X and S](../assets/tutorials/web-class/4-the-copy.png#only-light)
   ![A student's own copy with evidence on X and S](../assets/tutorials/web-class/4-the-copy-dark.png#only-dark)

A student without an account keeps at most 3 copies and other networks, each for 7 days after its last edit, in that
browser only. Signing in keeps them for good. The guide has [what a guest can do](../user-guide/web-editor.md#working-as-a-guest).

## 4. The class works in your network

For an exercise done together, give a link to edit, and keep the editing to yourself until the class is ready.

1. Click **Share** and switch on **Everybody else only watches**.
2. Change **Can view** to **Can edit**, click **New link**, and copy the link. To make it end with the class, choose
   an end under **ends**. Send it to everybody.

   ![The Share dialog with Everybody else only watches on, and a link to edit](../assets/tutorials/web-class/5-only-watches.png#only-light)
   ![The Share dialog with Everybody else only watches on, and a link to edit](../assets/tutorials/web-class/5-only-watches-dark.png#only-dark)

3. Show what you want to show. For now the students only watch, with a link that says **Can edit**.

   ![A student with the edit link can only watch for now](../assets/tutorials/web-class/6-learner-watches.png#only-light)
   ![A student with the edit link can only watch for now](../assets/tutorials/web-class/6-learner-watches-dark.png#only-dark)

4. When it is their turn, click **Others only watch**, the button with an eye beside the network's name, and then
   **Switch off**.

   ![The Others only watch button and Switch off](../assets/tutorials/web-class/7-switch-off.png#only-light)
   ![The Others only watch button and Switch off](../assets/tutorials/web-class/7-switch-off-dark.png#only-dark)

5. The students read **You can edit this network again.** and can change the same network. To go on showing, switch the
   class mode on again in **Share**.

   ![A student can edit again](../assets/tutorials/web-class/8-learner-edits.png#only-light)
   ![A student can edit again](../assets/tutorials/web-class/8-learner-edits-dark.png#only-dark)

6. After the class, click **Share** and **Revoke** next to each link, unless it has ended by itself.

## With a large class

- **Many students behind one internet connection,** as in a school: at most 60 editors, watching or working, can be open
  there at once, and people without an account can together make 100 edits a second. A server you run yourself can
  [change these limits](../developer/web-limits.md).
- **The whole server** has room for at most 180 open editors, everybody who uses it counted, so a very large class on
  web.unbbayes.org may not all get in. A server you run yourself can raise this too.

## What next

- [With a class](../user-guide/web-editor.md#with-a-class) in the user guide says what happens to what somebody was
  typing when you switch the class mode on.
- [Your first network in the browser](web.md) is a good start for the students.
