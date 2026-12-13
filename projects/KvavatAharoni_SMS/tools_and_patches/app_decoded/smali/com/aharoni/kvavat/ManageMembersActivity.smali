.class public Lcom/aharoni/kvavat/ManageMembersActivity;
.super Landroid/support/v7/app/AppCompatActivity;
.source "ManageMembersActivity.java"


# instance fields
.field private db:Lcom/aharoni/kvavat/db/DatabaseHelper;

.field private groupId:J

.field private members:Ljava/util/List;
    .annotation system Ldalvik/annotation/Signature;
        value = {
            "Ljava/util/List<",
            "Lcom/aharoni/kvavat/model/Contact;",
            ">;"
        }
    .end annotation
.end field

.field private listView:Landroid/widget/ListView;


# direct methods
.method public constructor <init>()V
    .locals 0

    invoke-direct {p0}, Landroid/support/v7/app/AppCompatActivity;-><init>()V

    return-void
.end method


# virtual methods
.method protected onCreate(Landroid/os/Bundle;)V
    .locals 8
    .param p1, "savedInstanceState"    # Landroid/os/Bundle;

    invoke-super {p0, p1}, Landroid/support/v7/app/AppCompatActivity;->onCreate(Landroid/os/Bundle;)V

    # setContentView with a simple layout built in code
    new-instance v0, Landroid/widget/LinearLayout;
    invoke-direct {v0, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    const/4 v1, 0x1
    invoke-virtual {v0, v1}, Landroid/widget/LinearLayout;->setOrientation(I)V

    new-instance v1, Landroid/widget/ListView;
    invoke-direct {v1, p0}, Landroid/widget/ListView;-><init>(Landroid/content/Context;)V

    iput-object v1, p0, Lcom/aharoni/kvavat/ManageMembersActivity;->listView:Landroid/widget/ListView;

    new-instance v2, Landroid/widget/LinearLayout$LayoutParams;
    const/4 v3, -1
    const/4 v4, -1
    invoke-direct {v2, v3, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V
    invoke-virtual {v0, v1, v2}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    invoke-virtual {p0, v0}, Lcom/aharoni/kvavat/ManageMembersActivity;->setContentView(Landroid/view/View;)V

    # Get groupId from intent
    invoke-virtual {p0}, Lcom/aharoni/kvavat/ManageMembersActivity;->getIntent()Landroid/content/Intent;
    move-result-object v2

    const-string v3, "group_id"
    const-wide/16 v4, -0x1
    invoke-virtual {v2, v3, v4, v5}, Landroid/content/Intent;->getLongExtra(Ljava/lang/String;J)J
    move-result-wide v4

    iput-wide v4, p0, Lcom/aharoni/kvavat/ManageMembersActivity;->groupId:J

    # Init DB
    invoke-static {p0}, Lcom/aharoni/kvavat/db/DatabaseHelper;->getInstance(Landroid/content/Context;)Lcom/aharoni/kvavat/db/DatabaseHelper;
    move-result-object v2
    iput-object v2, p0, Lcom/aharoni/kvavat/ManageMembersActivity;->db:Lcom/aharoni/kvavat/db/DatabaseHelper;

    # Load members
    invoke-direct {p0}, Lcom/aharoni/kvavat/ManageMembersActivity;->loadMembers()V

    # Set title
    const-string v2, "\u05e0\u05d4\u05dc \u05d7\u05d1\u05e8\u05d9\u05dd"
    invoke-virtual {p0, v2}, Lcom/aharoni/kvavat/ManageMembersActivity;->setTitle(Ljava/lang/CharSequence;)V

    return-void
.end method

.method private loadMembers()V
    .locals 6

    iget-object v0, p0, Lcom/aharoni/kvavat/ManageMembersActivity;->db:Lcom/aharoni/kvavat/db/DatabaseHelper;
    iget-wide v1, p0, Lcom/aharoni/kvavat/ManageMembersActivity;->groupId:J

    invoke-virtual {v0, v1, v2}, Lcom/aharoni/kvavat/db/DatabaseHelper;->getMembersOfGroup(J)Ljava/util/List;
    move-result-object v0

    iput-object v0, p0, Lcom/aharoni/kvavat/ManageMembersActivity;->members:Ljava/util/List;

    # Build string array of names for ArrayAdapter
    invoke-interface {v0}, Ljava/util/List;->size()I
    move-result v1

    new-array v2, v1, [Ljava/lang/String;

    const/4 v3, 0x0

    :loop_start
    if-ge v3, v1, :loop_end

    invoke-interface {v0, v3}, Ljava/util/List;->get(I)Ljava/lang/Object;
    move-result-object v4

    check-cast v4, Lcom/aharoni/kvavat/model/Contact;

    invoke-virtual {v4}, Lcom/aharoni/kvavat/model/Contact;->getName()Ljava/lang/String;
    move-result-object v5

    aput-object v5, v2, v3

    add-int/lit8 v3, v3, 0x1
    goto :loop_start
    :loop_end

    # Create ArrayAdapter
    new-instance v3, Landroid/widget/ArrayAdapter;
    const v4, 0x10600001
    invoke-direct {v3, p0, v4, v2}, Landroid/widget/ArrayAdapter;-><init>(Landroid/content/Context;I[Ljava/lang/Object;)V

    iget-object v4, p0, Lcom/aharoni/kvavat/ManageMembersActivity;->listView:Landroid/widget/ListView;
    invoke-virtual {v4, v3}, Landroid/widget/ListView;->setAdapter(Landroid/widget/ListAdapter;)V

    # Set item long-click to remove
    new-instance v3, Lcom/aharoni/kvavat/ManageMembersActivity$1;
    invoke-direct {v3, p0}, Lcom/aharoni/kvavat/ManageMembersActivity$1;-><init>(Lcom/aharoni/kvavat/ManageMembersActivity;)V

    invoke-virtual {v4, v3}, Landroid/widget/ListView;->setOnItemLongClickListener(Landroid/widget/AdapterView$OnItemLongClickListener;)V

    return-void
.end method

.method static synthetic access$000(Lcom/aharoni/kvavat/ManageMembersActivity;)Ljava/util/List;
    .locals 1
    .param p0, "x0"    # Lcom/aharoni/kvavat/ManageMembersActivity;

    iget-object v0, p0, Lcom/aharoni/kvavat/ManageMembersActivity;->members:Ljava/util/List;

    return-object v0
.end method

.method static synthetic access$100(Lcom/aharoni/kvavat/ManageMembersActivity;)Lcom/aharoni/kvavat/db/DatabaseHelper;
    .locals 1
    .param p0, "x0"    # Lcom/aharoni/kvavat/ManageMembersActivity;

    iget-object v0, p0, Lcom/aharoni/kvavat/ManageMembersActivity;->db:Lcom/aharoni/kvavat/db/DatabaseHelper;

    return-object v0
.end method

.method static synthetic access$200(Lcom/aharoni/kvavat/ManageMembersActivity;)J
    .locals 2
    .param p0, "x0"    # Lcom/aharoni/kvavat/ManageMembersActivity;

    iget-wide v0, p0, Lcom/aharoni/kvavat/ManageMembersActivity;->groupId:J

    return-wide v0
.end method

.method static synthetic access$300(Lcom/aharoni/kvavat/ManageMembersActivity;)V
    .locals 0
    .param p0, "x0"    # Lcom/aharoni/kvavat/ManageMembersActivity;

    invoke-direct {p0}, Lcom/aharoni/kvavat/ManageMembersActivity;->loadMembers()V

    return-void
.end method
