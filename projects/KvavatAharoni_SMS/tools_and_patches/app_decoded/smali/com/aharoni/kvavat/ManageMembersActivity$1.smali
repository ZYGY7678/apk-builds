.class Lcom/aharoni/kvavat/ManageMembersActivity$1;
.super Ljava/lang/Object;
.source "ManageMembersActivity.java"

.implements Landroid/widget/AdapterView$OnItemLongClickListener;

.annotation system Ldalvik/annotation/EnclosingMethod;
    value = Lcom/aharoni/kvavat/ManageMembersActivity;->loadMembers()V
.end annotation

.annotation system Ldalvik/annotation/InnerClass;
    accessFlags = 0x0
    name = null
.end annotation


# instance fields
.field final synthetic this$0:Lcom/aharoni/kvavat/ManageMembersActivity;


# direct methods
.method constructor <init>(Lcom/aharoni/kvavat/ManageMembersActivity;)V
    .locals 0
    .param p1, "this$0"    # Lcom/aharoni/kvavat/ManageMembersActivity;

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    iput-object p1, p0, Lcom/aharoni/kvavat/ManageMembersActivity$1;->this$0:Lcom/aharoni/kvavat/ManageMembersActivity;

    return-void
.end method


# virtual methods
.method public onItemLongClick(Landroid/widget/AdapterView;Landroid/view/View;IJ)Z
    .locals 6
    .param p1, "parent"    # Landroid/widget/AdapterView;
    .param p2, "view"    # Landroid/view/View;
    .param p3, "position"    # I
    .param p4, "id"    # J

    iget-object v0, p0, Lcom/aharoni/kvavat/ManageMembersActivity$1;->this$0:Lcom/aharoni/kvavat/ManageMembersActivity;

    invoke-static {v0}, Lcom/aharoni/kvavat/ManageMembersActivity;->access$000(Lcom/aharoni/kvavat/ManageMembersActivity;)Ljava/util/List;
    move-result-object v1

    invoke-interface {v1, p3}, Ljava/util/List;->get(I)Ljava/lang/Object;
    move-result-object v1

    check-cast v1, Lcom/aharoni/kvavat/model/Contact;

    # Get db and groupId
    iget-object v2, p0, Lcom/aharoni/kvavat/ManageMembersActivity$1;->this$0:Lcom/aharoni/kvavat/ManageMembersActivity;
    invoke-static {v2}, Lcom/aharoni/kvavat/ManageMembersActivity;->access$100(Lcom/aharoni/kvavat/ManageMembersActivity;)Lcom/aharoni/kvavat/db/DatabaseHelper;
    move-result-object v2

    iget-object v3, p0, Lcom/aharoni/kvavat/ManageMembersActivity$1;->this$0:Lcom/aharoni/kvavat/ManageMembersActivity;
    invoke-static {v3}, Lcom/aharoni/kvavat/ManageMembersActivity;->access$200(Lcom/aharoni/kvavat/ManageMembersActivity;)J
    move-result-wide v3

    invoke-virtual {v1}, Lcom/aharoni/kvavat/model/Contact;->getId()J
    move-result-wide v5

    invoke-virtual {v2, v3, v4, v5, v6}, Lcom/aharoni/kvavat/db/DatabaseHelper;->removeMemberFromGroup(JJ)V

    # Reload list
    iget-object v2, p0, Lcom/aharoni/kvavat/ManageMembersActivity$1;->this$0:Lcom/aharoni/kvavat/ManageMembersActivity;
    invoke-static {v2}, Lcom/aharoni/kvavat/ManageMembersActivity;->access$300(Lcom/aharoni/kvavat/ManageMembersActivity;)V

    # Show toast
    iget-object v2, p0, Lcom/aharoni/kvavat/ManageMembersActivity$1;->this$0:Lcom/aharoni/kvavat/ManageMembersActivity;

    invoke-virtual {v1}, Lcom/aharoni/kvavat/model/Contact;->getName()Ljava/lang/String;
    move-result-object v3

    new-instance v4, Ljava/lang/StringBuilder;
    invoke-direct {v4}, Ljava/lang/StringBuilder;-><init>()V
    invoke-virtual {v4, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    move-result-object v4
    const-string v5, " \u05d4\u05d5\u05e1\u05e8 \u05de\u05d4\u05e7\u05d1\u05d5\u05e6\u05d4"
    invoke-virtual {v4, v5}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    move-result-object v4
    invoke-virtual {v4}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v3

    const/4 v4, 0x0
    invoke-static {v2, v3, v4}, Landroid/widget/Toast;->makeText(Landroid/content/Context;Ljava/lang/CharSequence;I)Landroid/widget/Toast;
    move-result-object v2
    invoke-virtual {v2}, Landroid/widget/Toast;->show()V

    const/4 v0, 0x1
    return v0
.end method
